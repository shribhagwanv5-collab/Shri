package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.GameRepository
import com.example.model.User
import com.example.ui.components.LoginSliderCaptchaDialog
import com.example.ui.components.makePhoneCall
import com.example.ui.components.openWhatsApp
import androidx.compose.foundation.BorderStroke
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.BiometricAuthHelper
import com.example.util.FirebasePhoneOtpHelper
import com.example.util.GmailAlertSender
import com.example.util.GmailOtpProviderOption
import com.example.util.LocalAppStrings
import com.example.util.findActivity

enum class AuthMode { LOGIN, SIGNUP }
enum class AuthOtpChannel(val label: String) {
    NONE("No OTP"),
    SMS("📱 SMS OTP"),
    WHATSAPP("💬 WhatsApp"),
    GMAIL("📩 Gmail")
}

@Composable
fun AuthScreen(
    repository: GameRepository,
    onAuthSuccess: (User) -> Unit,
    onOpenSupport: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    isPopupOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val strings = LocalAppStrings.current
    val currentLanguageCode by repository.appLanguage.collectAsState()
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val authAdminConfig by repository.adminConfig.collectAsState()
    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }

    // Login Form State (always blank — never prefill or expose saved numbers/accounts)
    var loginMobile by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var useOtpLogin by remember { mutableStateOf(false) }
    var loginOtpChannel by remember { mutableStateOf(AuthOtpChannel.SMS) }
    var loginOtpEmail by remember { mutableStateOf("") }
    var loginFirebaseOtpPassword by remember { mutableStateOf("") }
    var loginOtpCode by remember { mutableStateOf("") }
    var loginSmsVerificationId by remember { mutableStateOf("") }
    var loginOtpSentInfo by remember { mutableStateOf<String?>(null) }

    // Signup Form State
    var signupName by remember { mutableStateOf("") }
    var signupMobile by remember { mutableStateOf("") }
    var signupEmail by remember { mutableStateOf("") }
    var signupEmailAlerts by remember { mutableStateOf(true) }
    var signupPassword by remember { mutableStateOf("") }
    var signupConfirmPassword by remember { mutableStateOf("") }
    var signupReferral by remember { mutableStateOf("") }
    var isSignupPasswordVisible by remember { mutableStateOf(false) }
    var signupOtpChannel by remember { mutableStateOf(AuthOtpChannel.NONE) }
    var signupOtpCode by remember { mutableStateOf("") }
    var signupSmsVerificationId by remember { mutableStateOf("") }
    var signupOtpSentInfo by remember { mutableStateOf<String?>(null) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showLoginCaptcha by remember { mutableStateOf(false) }
    var show18PlusDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    val pendingDeepLinkReferral by repository.pendingDeepLinkReferralCode.collectAsState()

    LaunchedEffect(pendingDeepLinkReferral) {
        val refFromLink = pendingDeepLinkReferral
        if (!refFromLink.isNullOrBlank()) {
            authMode = AuthMode.SIGNUP
            signupReferral = refFromLink
            successMessage = "🎁 Refer Link Detected! Code $refFromLink auto-fill ho gaya (₹100 Bonus)."
            repository.clearPendingDeepLinkReferralCode()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isPopupOverlay) {
                    Modifier
                        .background(Color.Black.copy(alpha = 0.72f))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .imePadding()
                } else {
                    Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .imePadding()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val formContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(if (isPopupOverlay) 16.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (isPopupOverlay) {
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = if (isMiningOnly) "🔐 VAULT LOGIN / SIGN UP" else "🔐 LOGIN / NEW NUMBER SIGN UP",
                            color = GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Logo & Title
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(
                        id = if (isMiningOnly) com.example.R.drawable.app_logo else com.example.R.drawable.img_club51_logo_1795389438837
                    ),
                    contentDescription = if (isMiningOnly) "ANGPT MINING Logo" else "51CLUB Logo",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(if (isPopupOverlay) 72.dp else 94.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, LuxuryBrushes.goldBezelHorizontal, CircleShape)
                )

                Spacer(modifier = Modifier.height(if (isPopupOverlay) 8.dp else 12.dp))

                Text(
                    text = if (isMiningOnly) "ANGPT MINING" else "51CLUB",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        letterSpacing = 1.4.sp,
                        fontSize = if (isPopupOverlay) 22.sp else 28.sp
                    )
                )

            Text(
                text = if (isMiningOnly) {
                    "Live APY Bitcoin Cloud Mining • 60D / 90D / 180D Plans • ₹ INR & USDT"
                } else {
                    "India's #1 Luxury Gaming • Aviator • Wingo • Sports • Instant UPI"
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick 7-Language Switcher Chips right on Auth Screen
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AppLanguage.entries.size) { index ->
                    val lang = AppLanguage.entries[index]
                    val isSel = currentLanguageCode == lang.code
                    Surface(
                        color = if (isSel) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, if (isSel) GoldLight else DarkBorder),
                        modifier = Modifier
                            .clickable { repository.setAppLanguage(lang.code) }
                            .testTag("auth_lang_chip_${lang.code}")
                    ) {
                        Text(
                            text = lang.nativeName,
                            color = if (isSel) DarkBackground else TextPrimary,
                            fontWeight = if (isSel) FontWeight.Black else FontWeight.SemiBold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Auth Card with Tabs
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(20.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.verticalGradient(listOf(GoldPrimary.copy(alpha = 0.6f), DarkBorder))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // TAB SWITCHER: LOGIN vs SIGNUP
                    TabRow(
                        selectedTabIndex = authMode.ordinal,
                        containerColor = DarkSurfaceVariant,
                        contentColor = GoldPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        Tab(
                            selected = authMode == AuthMode.LOGIN,
                            onClick = {
                                authMode = AuthMode.LOGIN
                                errorMessage = null
                                successMessage = null
                            },
                            text = {
                                Text(
                                    text = strings.loginTab,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (authMode == AuthMode.LOGIN) GoldPrimary else TextSecondary
                                )
                            },
                            modifier = Modifier.testTag("tab_login")
                        )
                        Tab(
                            selected = authMode == AuthMode.SIGNUP,
                            onClick = {
                                authMode = AuthMode.SIGNUP
                                errorMessage = null
                                successMessage = null
                            },
                            text = {
                                Text(
                                    text = strings.signupTab,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (authMode == AuthMode.SIGNUP) GoldPrimary else TextSecondary
                                )
                            },
                            modifier = Modifier.testTag("tab_signup")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Persistent Game ID & Referral Notice
                    Surface(
                        color = DarkBackground,
                        shape = RoundedCornerShape(10.dp),
                        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder))),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = NeonGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (authMode == AuthMode.LOGIN) {
                                    if (isMiningOnly) {
                                        "Permanent Vault ID: Logout ke baad login karne par aapka wahi Vault ID, Active Bitcoin Mining Plans aur Wallet Balance safe restore hoga."
                                    } else {
                                        "Permanent Game ID: Logout ke baad login karne par aapka wahi Game ID, VIP Level aur Wallet Balance safe restore hoga."
                                    }
                                } else {
                                    if (isMiningOnly) {
                                        "Safe & Instant Registration: Naya ANGPT MINING Vault account banayein aur turant Bitcoin Mining, 60D / 90D / 180D Plans shuru karein!"
                                    } else {
                                        "Safe & Instant Registration: Naya 51CLUB account banayein aur turant Aviator, Wingo, Casino aur Sports games khelna shuru karein!"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (authMode == AuthMode.LOGIN) {
                        // ==========================================
                        // LOGIN FORM
                        // ==========================================
                        Text(
                            text = strings.loginAccountTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Password vs OTP Login Mode Switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = if (!useOtpLogin) GoldPrimary.copy(alpha = 0.22f) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (!useOtpLogin) GoldPrimary else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        useOtpLogin = false
                                        errorMessage = null
                                        successMessage = null
                                    }
                                    .testTag("login_mode_password_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                                    Text(
                                        text = strings.passwordLoginTab,
                                        color = if (!useOtpLogin) GoldLight else TextSecondary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                color = if (useOtpLogin) NeonGreen.copy(alpha = 0.18f) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (useOtpLogin) NeonGreen else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        useOtpLogin = true
                                        errorMessage = null
                                        successMessage = null
                                    }
                                    .testTag("login_mode_otp_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                                    Text(
                                        text = strings.otpLoginTab,
                                        color = if (useOtpLogin) NeonGreen else TextSecondary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Mobile Number Input (always blank on load)
                        OutlinedTextField(
                            value = loginMobile,
                            onValueChange = { if (it.length <= 10) loginMobile = it.filter { ch -> ch.isDigit() } },
                            label = { Text(strings.mobileNumberLabel) },
                            placeholder = { Text("Enter 10-digit mobile number") },
                            leadingIcon = {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = GoldPrimary)
                            },
                            prefix = { Text("+91 ", color = TextSecondary, fontWeight = FontWeight.Bold) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_mobile_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (!useOtpLogin) {
                            // Password / PIN Input
                            OutlinedTextField(
                                value = loginPassword,
                                onValueChange = { loginPassword = it },
                                label = { Text(strings.passwordPinLabel) },
                                placeholder = { Text("Enter Password / PIN") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                        Icon(
                                            if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle password visibility",
                                            tint = TextSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldPrimary,
                                    focusedLabelColor = GoldPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        errorMessage = null
                                        successMessage = null
                                        showForgotPasswordDialog = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("forgot_password_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LockReset,
                                        contentDescription = strings.forgotPasswordBtn,
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.forgotPasswordBtn,
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Login Action Button
                            Button(
                                enabled = !isSubmitting,
                                onClick = {
                                    errorMessage = null
                                    successMessage = null
                                    if (loginMobile.length != 10) {
                                        errorMessage = "Please enter a valid 10-digit mobile number"
                                        return@Button
                                    }
                                    if (loginPassword.isBlank()) {
                                        errorMessage = "Please enter password or PIN"
                                        return@Button
                                    }
                                    showLoginCaptcha = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("login_submit_btn")
                            ) {
                                Icon(Icons.Default.Login, contentDescription = null, tint = DarkBackground)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.loginNowBtn,
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        } else {
                            // OTP LOGIN FLOW (SMS Firebase / WhatsApp / Gmail)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(AuthOtpChannel.SMS, AuthOtpChannel.WHATSAPP, AuthOtpChannel.GMAIL).forEach { ch ->
                                    val isSel = loginOtpChannel == ch
                                    Surface(
                                        color = if (isSel) GoldPrimary.copy(alpha = 0.2f) else DarkBackground,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (isSel) GoldPrimary else DarkBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                loginOtpChannel = ch
                                                loginOtpSentInfo = null
                                                errorMessage = null
                                            }
                                            .testTag("login_otp_channel_${ch.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                                            Text(
                                                text = ch.label,
                                                color = if (isSel) GoldLight else TextSecondary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            val isFirebaseGmailMode = authAdminConfig.gmailOtpProvider == GmailOtpProviderOption.FIREBASE_AUTH.id
                            val activeGmailOtpDigits = if (authAdminConfig.gmailOtpLength == 4) 4 else 6

                            if (loginOtpChannel == AuthOtpChannel.GMAIL) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isFirebaseGmailMode) {
                                        "🔥 Firebase Email Verification Active"
                                    } else {
                                        "📩 Active: ${GmailOtpProviderOption.fromId(authAdminConfig.gmailOtpProvider).title} • $activeGmailOtpDigits-Digit OTP"
                                    },
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = loginOtpEmail,
                                    onValueChange = { loginOtpEmail = it.trim() },
                                    label = { Text("Registered Gmail ID") },
                                    placeholder = { Text("name@gmail.com") },
                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = GoldPrimary,
                                        focusedLabelColor = GoldPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_otp_email_input")
                                )
                                if (isFirebaseGmailMode) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = loginFirebaseOtpPassword,
                                        onValueChange = { loginFirebaseOtpPassword = it },
                                        label = { Text("Account Password (Min 6 chars for Firebase Auth)") },
                                        placeholder = { Text("6+ character password") },
                                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary) },
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = GoldPrimary,
                                            focusedLabelColor = GoldPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("login_otp_firebase_password_input")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                enabled = !isSubmitting,
                                onClick = {
                                    errorMessage = null
                                    successMessage = null
                                    loginOtpSentInfo = null
                                    when (loginOtpChannel) {
                                        AuthOtpChannel.SMS -> {
                                            val act = context.findActivity()
                                            if (loginMobile.length != 10) {
                                                errorMessage = "Please enter a valid 10-digit mobile number"
                                                return@OutlinedButton
                                            }
                                            if (act == null) {
                                                errorMessage = "Unable to launch SMS OTP from current context"
                                                return@OutlinedButton
                                            }
                                            isSubmitting = true
                                            FirebasePhoneOtpHelper.sendSmsOtp(
                                                activity = act,
                                                mobile10Digits = loginMobile,
                                                onCodeSent = { verId ->
                                                    isSubmitting = false
                                                    loginSmsVerificationId = verId
                                                    loginOtpSentInfo = "✅ SMS OTP +91 $loginMobile par bhej diya gaya hai!"
                                                },
                                                onAutoVerified = {
                                                    isSubmitting = false
                                                    repository.completeSmsOtpLogin(loginMobile)
                                                        .onSuccess { onAuthSuccess(it) }
                                                        .onFailure { errorMessage = it.message }
                                                },
                                                onFailed = { err ->
                                                    isSubmitting = false
                                                    errorMessage = err
                                                }
                                            )
                                        }

                                        AuthOtpChannel.WHATSAPP -> {
                                            isSubmitting = true
                                            repository.requestWhatsAppOtp(loginMobile, "LOGIN") { ok, msg ->
                                                isSubmitting = false
                                                if (ok) loginOtpSentInfo = msg else errorMessage = msg
                                            }
                                        }

                                        AuthOtpChannel.GMAIL -> {
                                            isSubmitting = true
                                            repository.requestGmailOtp(
                                                email = loginOtpEmail,
                                                purpose = "LOGIN",
                                                mobileHint = loginMobile,
                                                passwordHint = loginFirebaseOtpPassword
                                            ) { ok, msg ->
                                                isSubmitting = false
                                                if (ok) loginOtpSentInfo = msg else errorMessage = msg
                                            }
                                        }

                                        AuthOtpChannel.NONE -> Unit
                                    }
                                },
                                border = BorderStroke(1.dp, GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_send_otp_btn")
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (loginOtpChannel == AuthOtpChannel.GMAIL && isFirebaseGmailMode) {
                                        if (isSubmitting) "SENDING..." else "SEND VERIFY LINK"
                                    } else {
                                        if (isSubmitting) "SENDING OTP..." else strings.sendOtpBtn
                                    },
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }

                            if (isSubmitting) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = GoldPrimary)
                            }
                            if (!loginOtpSentInfo.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(loginOtpSentInfo!!, color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (!errorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = errorMessage!!,
                                    color = NeonRed,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (!(loginOtpChannel == AuthOtpChannel.GMAIL && isFirebaseGmailMode)) {
                                OutlinedTextField(
                                    value = loginOtpCode,
                                    onValueChange = { if (it.length <= 6) loginOtpCode = it.filter { c -> c.isDigit() } },
                                    label = {
                                        Text(
                                            if (loginOtpChannel == AuthOtpChannel.GMAIL) {
                                                "Enter $activeGmailOtpDigits-Digit Gmail OTP"
                                            } else {
                                                strings.enterOtpLabel
                                            }
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Pin, contentDescription = null, tint = NeonGreen) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonGreen,
                                        focusedLabelColor = NeonGreen
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_otp_input")
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Button(
                                enabled = !isSubmitting,
                                onClick = {
                                    errorMessage = null
                                    successMessage = null
                                    when (loginOtpChannel) {
                                        AuthOtpChannel.SMS -> {
                                            isSubmitting = true
                                            FirebasePhoneOtpHelper.verifySmsOtpCode(loginSmsVerificationId, loginOtpCode) { verRes ->
                                                isSubmitting = false
                                                verRes.onSuccess {
                                                    repository.completeSmsOtpLogin(loginMobile)
                                                        .onSuccess { user -> onAuthSuccess(user) }
                                                        .onFailure { errorMessage = it.message }
                                                }.onFailure { err ->
                                                    errorMessage = err.message ?: "Invalid SMS OTP"
                                                }
                                            }
                                        }

                                        AuthOtpChannel.WHATSAPP -> {
                                            isSubmitting = true
                                            repository.loginWithWhatsAppOtp(loginMobile, loginOtpCode) { res ->
                                                isSubmitting = false
                                                res.onSuccess { onAuthSuccess(it) }
                                                    .onFailure { errorMessage = it.message ?: "Invalid WhatsApp OTP" }
                                            }
                                        }

                                        AuthOtpChannel.GMAIL -> {
                                            isSubmitting = true
                                            repository.loginWithGmailOtp(loginOtpEmail, loginOtpCode, loginMobile) { res ->
                                                isSubmitting = false
                                                res.onSuccess { onAuthSuccess(it) }
                                                    .onFailure { errorMessage = it.message ?: "Invalid Gmail OTP" }
                                            }
                                        }

                                        AuthOtpChannel.NONE -> Unit
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("login_verify_otp_btn")
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = DarkBackground)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (loginOtpChannel == AuthOtpChannel.GMAIL && isFirebaseGmailMode) {
                                        "CHECK VERIFIED GMAIL & LOGIN"
                                    } else {
                                        strings.verifyOtpBtn
                                    },
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val biometricEnabled by repository.biometricLoginEnabled.collectAsState()
                        if (biometricEnabled) {
                            OutlinedButton(
                                enabled = !isSubmitting,
                                onClick = {
                                    errorMessage = null
                                    BiometricAuthHelper.authenticate(
                                        context = context,
                                        title = "Face ID / Biometric VIP Login",
                                        subtitle = "Verify Face ID, Fingerprint or Device Lock",
                                        onSuccess = {
                                            repository.loginWithBiometrics()
                                                .onSuccess { user ->
                                                    Toast.makeText(
                                                        context,
                                                        "🔓 Face ID Verified! Welcome ${user.name}",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    onAuthSuccess(user)
                                                }
                                                .onFailure { err ->
                                                    errorMessage = err.message ?: "No saved account for Biometric Login."
                                                }
                                        },
                                        onError = { errMsg ->
                                            errorMessage = errMsg
                                        }
                                    )
                                },
                                border = BorderStroke(1.dp, EmeraldAccent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("biometric_login_btn")
                            ) {
                                Icon(Icons.Default.Fingerprint, contentDescription = "Face ID Login", tint = EmeraldAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "FACE ID / BIOMETRIC LOGIN 🔐",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // Switch to Sign Up link
                        Row(
                            modifier = Modifier.clickable {
                                authMode = AuthMode.SIGNUP
                                errorMessage = null
                                successMessage = null
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Don't have an account? ", color = TextSecondary, fontSize = 12.sp)
                            Text("Sign Up Now (खाता बनाएं)", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        // ==========================================
                        // SIGN UP FORM
                        // ==========================================
                        Text(
                            text = strings.createAccountTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Full Name
                        OutlinedTextField(
                            value = signupName,
                            onValueChange = { signupName = it },
                            label = { Text("Full Name (पूरा नाम)") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = GoldPrimary)
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_name_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Mobile Number
                        OutlinedTextField(
                            value = signupMobile,
                            onValueChange = { if (it.length <= 10) signupMobile = it.filter { ch -> ch.isDigit() } },
                            label = { Text("10-Digit Mobile Number") },
                            leadingIcon = {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = GoldPrimary)
                            },
                            prefix = { Text("+91 ", color = TextSecondary, fontWeight = FontWeight.Bold) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_mobile_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Gmail ID Input (Optional - Deposit & Withdrawal Alerts)
                        OutlinedTextField(
                            value = signupEmail,
                            onValueChange = { signupEmail = it.trim() },
                            label = { Text("Gmail ID (Optional - Deposit/Withdraw Alerts)") },
                            placeholder = { Text("example@gmail.com") },
                            leadingIcon = {
                                Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_email_input")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "📩 Deposit & Withdrawal par Gmail message mile",
                                    color = GoldLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = signupEmailAlerts,
                                    onCheckedChange = { signupEmailAlerts = it },
                                    modifier = Modifier.testTag("signup_email_alerts_switch")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Referral Code (Optional)
                        OutlinedTextField(
                            value = signupReferral,
                            onValueChange = { raw ->
                                signupReferral = if (raw.contains("://") || raw.contains("ref=", ignoreCase = true) || raw.contains("invitationCode=", ignoreCase = true) || raw.contains("\n")) {
                                    GameRepository.extractReferralCode(raw)
                                } else {
                                    raw.trim()
                                }
                            },
                            label = {
                                Text(
                                    if (authAdminConfig.isReferralEnabled) {
                                        "Referral Code / Link (Optional • ₹${authAdminConfig.defaultReferralBonus.toInt()} Bonus)"
                                    } else {
                                        "Referral Code (Refer & Earn Paused / Failed)"
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = GoldPrimary)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val pasted = clipboardManager.getText()?.text?.toString().orEmpty().trim()
                                        if (pasted.isNotBlank()) {
                                            signupReferral = GameRepository.extractReferralCode(pasted).ifBlank { pasted }
                                        }
                                    },
                                    modifier = Modifier.testTag("signup_paste_referral_btn")
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste Referral Code", tint = GoldPrimary)
                                }
                            },
                            supportingText = if (!authAdminConfig.isReferralEnabled) {
                                {
                                    Text(
                                        text = "⚠️ Referrals abhi Admin dwara band hain (Refer Failed hoga).",
                                        color = NeonRed,
                                        fontSize = 10.sp
                                    )
                                }
                            } else null,
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_referral_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Create Password / Security PIN
                        OutlinedTextField(
                            value = signupPassword,
                            onValueChange = { signupPassword = it },
                            label = { Text("Create Password / Security PIN") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary)
                            },
                            trailingIcon = {
                                IconButton(onClick = { isSignupPasswordVisible = !isSignupPasswordVisible }) {
                                    Icon(
                                        if (isSignupPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password visibility",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (isSignupPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_password_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Confirm Password
                        OutlinedTextField(
                            value = signupConfirmPassword,
                            onValueChange = { signupConfirmPassword = it },
                            label = { Text("Confirm Password (पासवर्ड दोबारा डालें)") },
                            leadingIcon = {
                                Icon(Icons.Default.LockReset, contentDescription = null, tint = GoldPrimary)
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_confirm_password_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Signup OTP Channel Selector (Optional Real SMS / WhatsApp / Gmail OTP)
                        Text(
                            text = "🔐 OTP Verification (Optional):",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AuthOtpChannel.entries.forEach { ch ->
                                val isSel = signupOtpChannel == ch
                                Surface(
                                    color = if (isSel) GoldPrimary.copy(alpha = 0.22f) else DarkBackground,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isSel) GoldPrimary else DarkBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            signupOtpChannel = ch
                                            signupOtpSentInfo = null
                                            errorMessage = null
                                        }
                                        .testTag("signup_otp_channel_${ch.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                                        Text(
                                            text = ch.label,
                                            color = if (isSel) GoldLight else TextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (signupOtpChannel != AuthOtpChannel.NONE) {
                            val isSignupFirebaseGmail = signupOtpChannel == AuthOtpChannel.GMAIL &&
                                authAdminConfig.gmailOtpProvider == GmailOtpProviderOption.FIREBASE_AUTH.id
                            val signupGmailDigits = if (authAdminConfig.gmailOtpLength == 4) 4 else 6

                            Spacer(modifier = Modifier.height(8.dp))
                            if (signupOtpChannel == AuthOtpChannel.GMAIL) {
                                Text(
                                    text = if (isSignupFirebaseGmail) {
                                        "🔥 Firebase Email Verification link Gmail par bheja jayega"
                                    } else {
                                        "📩 Gmail OTP Mode: ${GmailOtpProviderOption.fromId(authAdminConfig.gmailOtpProvider).title} ($signupGmailDigits-Digit)"
                                    },
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isSignupFirebaseGmail) {
                                    OutlinedTextField(
                                        value = signupOtpCode,
                                        onValueChange = { if (it.length <= 6) signupOtpCode = it.filter { c -> c.isDigit() } },
                                        label = {
                                            Text(
                                                if (signupOtpChannel == AuthOtpChannel.GMAIL) {
                                                    "Enter $signupGmailDigits-Digit OTP"
                                                } else {
                                                    strings.enterOtpLabel
                                                }
                                            )
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("signup_otp_input")
                                    )
                                }
                                OutlinedButton(
                                    enabled = !isSubmitting,
                                    onClick = {
                                        errorMessage = null
                                        signupOtpSentInfo = null
                                        when (signupOtpChannel) {
                                            AuthOtpChannel.SMS -> {
                                                val act = context.findActivity()
                                                if (signupMobile.length != 10) {
                                                    errorMessage = "Please enter 10-digit mobile number first"
                                                    return@OutlinedButton
                                                }
                                                if (act == null) {
                                                    errorMessage = "Unable to launch SMS OTP"
                                                    return@OutlinedButton
                                                }
                                                isSubmitting = true
                                                FirebasePhoneOtpHelper.sendSmsOtp(
                                                    activity = act,
                                                    mobile10Digits = signupMobile,
                                                    onCodeSent = { verId ->
                                                        isSubmitting = false
                                                        signupSmsVerificationId = verId
                                                        signupOtpSentInfo = "✅ SMS OTP +91 $signupMobile par bheja gaya!"
                                                    },
                                                    onAutoVerified = {
                                                        isSubmitting = false
                                                        signupOtpSentInfo = "✅ Phone Auto-Verified! Create Account dabayein."
                                                    },
                                                    onFailed = { err ->
                                                        isSubmitting = false
                                                        errorMessage = err
                                                    }
                                                )
                                            }
                                            AuthOtpChannel.WHATSAPP -> {
                                                isSubmitting = true
                                                repository.requestWhatsAppOtp(signupMobile, "SIGNUP", signupName) { ok, msg ->
                                                    isSubmitting = false
                                                    if (ok) signupOtpSentInfo = msg else errorMessage = msg
                                                }
                                            }
                                            AuthOtpChannel.GMAIL -> {
                                                isSubmitting = true
                                                repository.requestGmailOtp(
                                                    email = signupEmail,
                                                    purpose = "SIGNUP",
                                                    playerName = signupName,
                                                    mobileHint = signupMobile,
                                                    passwordHint = signupPassword
                                                ) { ok, msg ->
                                                    isSubmitting = false
                                                    if (ok) signupOtpSentInfo = msg else errorMessage = msg
                                                }
                                            }
                                            AuthOtpChannel.NONE -> Unit
                                        }
                                    },
                                    border = BorderStroke(1.dp, GoldPrimary),
                                    modifier = if (isSignupFirebaseGmail) {
                                        Modifier.fillMaxWidth().height(52.dp).testTag("signup_send_otp_btn")
                                    } else {
                                        Modifier.height(52.dp).testTag("signup_send_otp_btn")
                                    }
                                ) {
                                    Text(
                                        text = if (isSignupFirebaseGmail) {
                                            if (isSubmitting) "SENDING..." else "SEND VERIFY LINK"
                                        } else {
                                            if (isSubmitting) "SENDING..." else strings.sendOtpBtn
                                        },
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (isSubmitting) {
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = GoldPrimary)
                            }
                            if (!signupOtpSentInfo.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(signupOtpSentInfo!!, color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            if (!errorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = errorMessage!!,
                                    color = NeonRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Sign Up Action Button
                        Button(
                            enabled = !isSubmitting,
                            onClick = {
                                errorMessage = null
                                successMessage = null
                                if (signupName.isBlank()) {
                                    errorMessage = "Please enter your name"
                                    return@Button
                                }
                                if (signupMobile.length != 10) {
                                    errorMessage = "Please enter a valid 10-digit mobile number"
                                    return@Button
                                }
                                if (signupEmail.isNotBlank() && !GmailAlertSender.isValidEmail(signupEmail)) {
                                    errorMessage = "Please enter a valid Gmail ID (e.g. name@gmail.com)"
                                    return@Button
                                }
                                if (signupPassword.length < 4) {
                                    errorMessage = "Password/PIN must be at least 4 characters"
                                    return@Button
                                }
                                if (signupPassword != signupConfirmPassword) {
                                    errorMessage = "Passwords do not match. Please re-enter."
                                    return@Button
                                }

                                isSubmitting = true
                                when (signupOtpChannel) {
                                    AuthOtpChannel.NONE -> {
                                        val result = repository.registerUser(
                                            name = signupName,
                                            mobile = signupMobile,
                                            pin = signupPassword,
                                            referralCode = signupReferral,
                                            email = signupEmail.trim(),
                                            emailAlertsEnabled = signupEmailAlerts
                                        )
                                        isSubmitting = false
                                        result.onSuccess { onAuthSuccess(it) }
                                            .onFailure { errorMessage = it.message ?: "Signup failed." }
                                    }
                                    AuthOtpChannel.SMS -> {
                                        FirebasePhoneOtpHelper.verifySmsOtpCode(signupSmsVerificationId, signupOtpCode) { verRes ->
                                            verRes.onSuccess {
                                                val result = repository.registerUser(
                                                    name = signupName,
                                                    mobile = signupMobile,
                                                    pin = signupPassword,
                                                    referralCode = signupReferral,
                                                    email = signupEmail.trim(),
                                                    emailAlertsEnabled = signupEmailAlerts
                                                )
                                                isSubmitting = false
                                                result.onSuccess { onAuthSuccess(it) }
                                                    .onFailure { errorMessage = it.message ?: "Signup failed." }
                                            }.onFailure { err ->
                                                isSubmitting = false
                                                errorMessage = err.message ?: "Invalid SMS OTP"
                                            }
                                        }
                                    }
                                    AuthOtpChannel.WHATSAPP, AuthOtpChannel.GMAIL -> {
                                        repository.verifySignupOtpAndRegister(
                                            channel = signupOtpChannel.name,
                                            name = signupName,
                                            mobile = signupMobile,
                                            pin = signupPassword,
                                            referralCode = signupReferral,
                                            email = signupEmail.trim(),
                                            emailAlertsEnabled = signupEmailAlerts,
                                            otp = signupOtpCode
                                        ) { res ->
                                            isSubmitting = false
                                            res.onSuccess { onAuthSuccess(it) }
                                                .onFailure { errorMessage = it.message ?: "OTP verification failed" }
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("signup_submit_btn")
                        ) {
                            Icon(Icons.Default.AppRegistration, contentDescription = null, tint = DarkBackground)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.createAccountBtn,
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Switch to Login link
                        Row(
                            modifier = Modifier.clickable {
                                authMode = AuthMode.LOGIN
                                errorMessage = null
                                successMessage = null
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Already have an account? ", color = TextSecondary, fontSize = 12.sp)
                            Text("Login here (लॉगिन करें)", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    // Error & Success Feedback
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = NeonRed,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                    }

                    if (successMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = successMessage ?: "",
                            color = NeonGreen,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 24x7 Customer Support Card for Login / Signup Help
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.4f), DarkBorder))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = "Customer Support",
                            tint = NeonGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Login/Signup Problem?",
                                color = TextGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "24x7 Live Chat Support",
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onOpenSupport,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.SupportAgent, contentDescription = "Live Support", tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Support", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        IconButton(
                            onClick = onOpenSupport,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(DarkSurfaceVariant)
                        ) {
                            Icon(Icons.Default.SmartToy, contentDescription = "Open Support Bot", tint = NeonGreen, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }



            Spacer(modifier = Modifier.height(14.dp))

            Responsible18PlusNoticeCard(
                onReadFull = { show18PlusDialog = true },
                compact = true,
                isMiningApp = isMiningOnly,
                modifier = Modifier.testTag("auth_18plus_notice_card")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showAboutDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "About App",
                        style = MaterialTheme.typography.labelSmall.copy(color = GoldLight, fontWeight = FontWeight.Bold)
                    )
                }
                Text("•", color = TextMuted, fontSize = 11.sp)
                Text(
                    text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                )
            }

            Spacer(modifier = Modifier.height(if (isPopupOverlay) 8.dp else 20.dp))
        }
        }

        if (isPopupOverlay) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xF70D111A)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.6.dp, LuxuryBrushes.goldBezelHorizontal),
                elevation = CardDefaults.cardElevation(defaultElevation = 18.dp),
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 18.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("auth_popup_modal")
            ) {
                formContent()
            }
        } else {
            formContent()
        }

        if (showLoginCaptcha) {
            LoginSliderCaptchaDialog(
                onVerified = {
                    showLoginCaptcha = false
                    isSubmitting = true
                    val result = repository.loginWithCredentials(loginMobile, loginPassword)
                    isSubmitting = false
                    result.onSuccess { user ->
                        val idLabel = if (isMiningOnly) "Vault ID" else "Game ID"
                        Toast.makeText(
                            context,
                            "✅ Welcome ${user.name}!\n$idLabel: ${user.id} | Balance: ₹${String.format("%.2f", user.wallet.totalBalance)}",
                            Toast.LENGTH_LONG
                        ).show()
                        onAuthSuccess(user)
                    }.onFailure { e ->
                        errorMessage = e.message ?: "Login failed. Please check credentials."
                    }
                },
                onDismiss = { showLoginCaptcha = false }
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
        if (showForgotPasswordDialog) {
            ForgotPasswordDialog(
                repository = repository,
                initialMobile = loginMobile,
                titleText = strings.resetPasswordTitle,
                onDismiss = { showForgotPasswordDialog = false },
                onOpenSupport = {
                    showForgotPasswordDialog = false
                    onOpenSupport()
                },
                onResetSuccess = { resetMobile, newPwd ->
                    showForgotPasswordDialog = false
                    loginMobile = resetMobile
                    loginPassword = newPwd
                    errorMessage = null
                    successMessage = "✅ Password reset successful! Ab aap naye password se Login kar sakte hain."
                    Toast.makeText(
                        context,
                        "✅ Password updated! Login with your new password.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }
}

private enum class ForgotPasswordStep {
    FIND_ACCOUNT,
    VERIFY_OWNER,
    SET_NEW_PASSWORD
}

@Composable
private fun ForgotPasswordDialog(
    repository: GameRepository,
    initialMobile: String,
    titleText: String,
    onDismiss: () -> Unit,
    onOpenSupport: () -> Unit,
    onResetSuccess: (mobile: String, newPassword: String) -> Unit
) {
    val context = LocalContext.current
    val biometricEnabled by repository.biometricLoginEnabled.collectAsState()
    val lastBioMobile by repository.lastBiometricMobile.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val hasOtpProxy = remember(adminConfig.otpBackendProxyUrl) {
        repository.isWhatsAppAutoApiConfigured()
    }

    var step by remember { mutableStateOf(ForgotPasswordStep.FIND_ACCOUNT) }
    var mobileInput by remember { mutableStateOf(initialMobile.filter { it.isDigit() }.take(10)) }
    var foundAccount by remember { mutableStateOf<GameRepository.ForgotPasswordAccountInfo?>(null) }
    var verificationInput by remember { mutableStateOf("") }
    var otpChannel by remember { mutableStateOf("") }
    var smsVerificationId by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var otpInfoMsg by remember { mutableStateOf<String?>(null) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showNewPwd by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LockReset, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(titleText, color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (step) {
                    ForgotPasswordStep.FIND_ACCOUNT -> {
                        Text(
                            text = "Apna registered 10-digit Mobile Number dalein. Hum aapka account verify karke naya Password set karne me madad karenge.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = mobileInput,
                            onValueChange = {
                                if (it.length <= 10) mobileInput = it.filter { ch -> ch.isDigit() }
                                dialogError = null
                            },
                            label = { Text("10-Digit Mobile Number") },
                            prefix = { Text("+91 ", color = TextSecondary, fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = GoldPrimary) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_mobile_input")
                        )
                    }

                    ForgotPasswordStep.VERIFY_OWNER -> {
                        val acct = foundAccount
                        if (acct != null) {
                            val maskedName = acct.name.firstOrNull()?.let { "$it***" } ?: "***"
                            val maskedId = if (acct.gameId.length >= 4) "${acct.gameId.take(3)}***${acct.gameId.takeLast(1)}" else "***"
                            val maskedEmail = if (acct.email.contains("@")) {
                                "${acct.email.take(1)}***@${acct.email.substringAfter("@")}"
                            } else "Not linked"
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("✅ Account Found (+91 ${acct.mobileNumber})", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("Hint: Name $maskedName • ID $maskedId • Gmail $maskedEmail", color = GoldLight, fontSize = 11.sp)
                                }
                            }

                            Text(
                                text = "Verification ke liye apna Registered Name, Gmail ID, ya Game ID dalein:",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            OutlinedTextField(
                                value = verificationInput,
                                onValueChange = {
                                    verificationInput = it
                                    dialogError = null
                                },
                                label = { Text("Registered Name / Gmail / Game ID") },
                                leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = GoldPrimary) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldPrimary,
                                    focusedLabelColor = GoldPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("forgot_verify_input")
                            )

                            if (biometricEnabled && lastBioMobile == acct.mobileNumber) {
                                OutlinedButton(
                                    onClick = {
                                        dialogError = null
                                        BiometricAuthHelper.authenticate(
                                            context = context,
                                            title = "Verify Account Ownership",
                                            subtitle = "Use Face ID / Fingerprint to reset password",
                                            onSuccess = {
                                                step = ForgotPasswordStep.SET_NEW_PASSWORD
                                            },
                                            onError = { err -> dialogError = err }
                                        )
                                    },
                                    border = BorderStroke(1.dp, EmeraldAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("forgot_biometric_verify_btn")
                                ) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = EmeraldAccent)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("VERIFY WITH FACE ID / FINGERPRINT", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }

                            HorizontalDivider(color = DarkBorder)
                            Text("Or verify via OTP (SMS / WhatsApp / Gmail):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    enabled = !isLoading,
                                    onClick = {
                                        val act = context.findActivity()
                                        if (act == null) {
                                            dialogError = "Unable to launch SMS OTP"
                                            return@OutlinedButton
                                        }
                                        isLoading = true
                                        dialogError = null
                                        FirebasePhoneOtpHelper.sendSmsOtp(
                                            activity = act,
                                            mobile10Digits = acct.mobileNumber,
                                            onCodeSent = { verId ->
                                                isLoading = false
                                                smsVerificationId = verId
                                                otpChannel = "SMS"
                                                otpInfoMsg = "✅ SMS OTP +91 ${acct.mobileNumber} par bhej diya gaya hai!"
                                            },
                                            onAutoVerified = {
                                                isLoading = false
                                                step = ForgotPasswordStep.SET_NEW_PASSWORD
                                            },
                                            onFailed = { err ->
                                                isLoading = false
                                                dialogError = err
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("forgot_send_sms_otp_btn")
                                ) {
                                    Text("SMS OTP", fontSize = 10.sp, color = GoldLight, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                OutlinedButton(
                                    enabled = !isLoading,
                                    onClick = {
                                        isLoading = true
                                        dialogError = null
                                        repository.requestWhatsAppOtp(acct.mobileNumber, "FORGOT_PASSWORD", acct.name) { ok, msg ->
                                            isLoading = false
                                            if (ok) {
                                                otpChannel = "WHATSAPP"
                                                otpInfoMsg = msg
                                            } else {
                                                dialogError = msg
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("forgot_send_wa_otp_btn")
                                ) {
                                    Text("WhatsApp", fontSize = 10.sp, color = NeonGreen, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                if (acct.email.isNotBlank()) {
                                    val isForgotFirebaseGmail = adminConfig.gmailOtpProvider == GmailOtpProviderOption.FIREBASE_AUTH.id
                                    OutlinedButton(
                                        enabled = !isLoading,
                                        onClick = {
                                            isLoading = true
                                            dialogError = null
                                            repository.requestGmailOtp(acct.email, "FORGOT_PASSWORD", acct.name, acct.mobileNumber) { ok, msg ->
                                                isLoading = false
                                                if (ok) {
                                                    otpChannel = if (isForgotFirebaseGmail) "FIREBASE_RESET" else "GMAIL"
                                                    otpInfoMsg = msg
                                                } else {
                                                    dialogError = msg
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("forgot_send_gmail_otp_btn")
                                    ) {
                                        Text(
                                            text = if (isForgotFirebaseGmail) "Reset Link" else "Gmail OTP",
                                            fontSize = 10.sp,
                                            color = GoldPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (otpChannel.isNotBlank()) {
                                if (otpInfoMsg != null) {
                                    Text(otpInfoMsg!!, color = NeonGreen, fontSize = 10.sp)
                                }
                                if (otpChannel != "FIREBASE_RESET") {
                                    val gmailDigits = if (adminConfig.gmailOtpLength == 4) 4 else 6
                                    OutlinedTextField(
                                        value = otpInput,
                                        onValueChange = { if (it.length <= 6) otpInput = it.filter { c -> c.isDigit() } },
                                        label = {
                                            Text(
                                                if (otpChannel == "GMAIL") "Enter $gmailDigits-Digit Gmail OTP"
                                                else "Enter $otpChannel OTP"
                                            )
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("forgot_otp_input")
                                    )
                                    Button(
                                        enabled = !isLoading && otpInput.length >= 4,
                                        onClick = {
                                            isLoading = true
                                            dialogError = null
                                            when (otpChannel) {
                                                "SMS" -> {
                                                    FirebasePhoneOtpHelper.verifySmsOtpCode(smsVerificationId, otpInput) { res ->
                                                        isLoading = false
                                                        res.onSuccess { step = ForgotPasswordStep.SET_NEW_PASSWORD }
                                                            .onFailure { dialogError = it.message }
                                                    }
                                                }
                                                "WHATSAPP" -> {
                                                    repository.verifyWhatsAppOtp(acct.mobileNumber, "FORGOT_PASSWORD", otpInput) { res ->
                                                        isLoading = false
                                                        res.onSuccess { step = ForgotPasswordStep.SET_NEW_PASSWORD }
                                                            .onFailure { dialogError = it.message }
                                                    }
                                                }
                                                else -> {
                                                    repository.verifyGmailOtp(acct.email, "FORGOT_PASSWORD", otpInput) { res ->
                                                        isLoading = false
                                                        res.onSuccess { step = ForgotPasswordStep.SET_NEW_PASSWORD }
                                                            .onFailure { dialogError = it.message }
                                                    }
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("forgot_verify_otp_btn")
                                    ) {
                                        Text("VERIFY OTP", color = DarkBackground, fontWeight = FontWeight.Black)
                                    }
                                }
                            }

                            TextButton(
                                onClick = onOpenSupport,
                                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
                            ) {
                                Text("Details bhool gaye? 24x7 Support", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    ForgotPasswordStep.SET_NEW_PASSWORD -> {
                        Text(
                            text = "✅ Account Verified (+91 $mobileInput). Ab apna naya Password / Security PIN set karein:",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = {
                                newPassword = it
                                dialogError = null
                            },
                            label = { Text("New Password / PIN (Min 4 chars)") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary) },
                            trailingIcon = {
                                IconButton(onClick = { showNewPwd = !showNewPwd }) {
                                    Icon(
                                        if (showNewPwd) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Toggle password visibility",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (showNewPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_new_password_input")
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                dialogError = null
                            },
                            label = { Text("Confirm New Password / PIN") },
                            leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null, tint = GoldPrimary) },
                            visualTransformation = if (showNewPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedLabelColor = GoldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_confirm_password_input")
                        )
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = GoldPrimary)
                }
                if (dialogError != null) {
                    Text(
                        text = dialogError!!,
                        color = NeonRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            when (step) {
                ForgotPasswordStep.FIND_ACCOUNT -> {
                    Button(
                        enabled = !isLoading,
                        onClick = {
                            dialogError = null
                            isLoading = true
                            repository.lookupAccountForPasswordReset(mobileInput) { res ->
                                isLoading = false
                                res.onSuccess { info ->
                                    foundAccount = info
                                    step = ForgotPasswordStep.VERIFY_OWNER
                                }.onFailure { err ->
                                    dialogError = err.message ?: "Account lookup failed"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("forgot_find_account_btn")
                    ) {
                        Text("Find Account", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }

                ForgotPasswordStep.VERIFY_OWNER -> {
                    Button(
                        enabled = !isLoading,
                        onClick = {
                            dialogError = null
                            repository.verifyAccountOwnershipForReset(mobileInput, verificationInput)
                                .onSuccess {
                                    step = ForgotPasswordStep.SET_NEW_PASSWORD
                                }
                                .onFailure { err ->
                                    dialogError = err.message ?: "Verification failed"
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("forgot_verify_details_btn")
                    ) {
                        Text("Verify & Continue", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }

                ForgotPasswordStep.SET_NEW_PASSWORD -> {
                    Button(
                        enabled = !isLoading,
                        onClick = {
                            dialogError = null
                            val trimmed = newPassword.trim()
                            if (trimmed.length < 4) {
                                dialogError = "New Password/PIN must be at least 4 characters"
                                return@Button
                            }
                            if (trimmed != confirmPassword.trim()) {
                                dialogError = "Passwords do not match. Please re-enter."
                                return@Button
                            }
                            repository.resetUserPassword(mobileInput, trimmed)
                                .onSuccess {
                                    onResetSuccess(mobileInput.filter { it.isDigit() }.takeLast(10), trimmed)
                                }
                                .onFailure { err ->
                                    dialogError = err.message ?: "Failed to update password"
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("forgot_reset_submit_btn")
                    ) {
                        Text("Reset Password", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (step == ForgotPasswordStep.FIND_ACCOUNT) {
                        onDismiss()
                    } else {
                        dialogError = null
                        step = ForgotPasswordStep.FIND_ACCOUNT
                    }
                },
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (step == ForgotPasswordStep.FIND_ACCOUNT) "Cancel" else "Back", color = TextSecondary)
            }
        }
    )
}

