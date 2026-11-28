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
import com.example.util.BiometricAuthHelper
import com.example.util.GmailAlertSender

enum class AuthMode { LOGIN, SIGNUP }

@Composable
fun AuthScreen(
    repository: GameRepository,
    onAuthSuccess: (User) -> Unit,
    onOpenSupport: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }

    // Login Form State
    var loginMobile by remember { mutableStateOf("9876543210") }
    var loginPassword by remember { mutableStateOf("1234") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    // Signup Form State
    var signupName by remember { mutableStateOf("") }
    var signupMobile by remember { mutableStateOf("") }
    var signupEmail by remember { mutableStateOf("") }
    var signupEmailAlerts by remember { mutableStateOf(true) }
    var signupPassword by remember { mutableStateOf("") }
    var signupConfirmPassword by remember { mutableStateOf("") }
    var signupReferral by remember { mutableStateOf("") }
    var isSignupPasswordVisible by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showLoginCaptcha by remember { mutableStateOf(false) }
    var show18PlusDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showAdminPinDialog by remember { mutableStateOf(false) }
    var authAdminPinInput by remember { mutableStateOf("") }
    var authAdminPinError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Logo & Title
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(
                    id = if (isMiningOnly) com.example.R.drawable.app_logo else com.example.R.drawable.img_club51_logo_1795389438837
                ),
                contentDescription = if (isMiningOnly) "ANGPT MINING Logo" else "51CLUB Logo",
                modifier = Modifier
                    .size(94.dp)
                    .clip(CircleShape)
                    .border(3.dp, GoldPrimary, CircleShape)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (isMiningOnly) "ANGPT MINING" else "51CLUB",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary,
                    letterSpacing = 1.4.sp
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

            Spacer(modifier = Modifier.height(20.dp))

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
                                    text = "LOGIN (लॉगिन)",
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
                                    text = "SIGN UP (नया खाता)",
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
                            text = if (isMiningOnly) "Login to Your ANGPT MINING Account" else "Login to Your 51CLUB Account",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Mobile Number Input
                        OutlinedTextField(
                            value = loginMobile,
                            onValueChange = { if (it.length <= 10) loginMobile = it.filter { ch -> ch.isDigit() } },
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
                                .testTag("login_mobile_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Password / PIN Input
                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it },
                            label = { Text("Password / Security PIN") },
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

                        Spacer(modifier = Modifier.height(14.dp))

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
                                text = "LOGIN NOW (लॉगिन करें)",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val biometricEnabled by repository.biometricLoginEnabled.collectAsState()
                        val lastBioMobile by repository.lastBiometricMobile.collectAsState()
                        if (biometricEnabled) {
                            OutlinedButton(
                                enabled = !isSubmitting,
                                onClick = {
                                    errorMessage = null
                                    BiometricAuthHelper.authenticate(
                                        context = context,
                                        title = "Face ID / Biometric VIP Login",
                                        subtitle = if (!lastBioMobile.isNullOrBlank())
                                            "Verify Face ID / Fingerprint for +91 $lastBioMobile"
                                        else
                                            "Verify Face ID, Fingerprint or Device Lock",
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
                            text = if (isMiningOnly) "Create New Mining Account" else "Create New Player Account",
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
                            onValueChange = { signupReferral = it.trim() },
                            label = { Text("Referral Code (Optional • ₹100 Bonus)") },
                            leadingIcon = {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = GoldPrimary)
                            },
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
                                val result = repository.registerUser(
                                    name = signupName,
                                    mobile = signupMobile,
                                    pin = signupPassword,
                                    referralCode = signupReferral,
                                    email = signupEmail.trim(),
                                    emailAlertsEnabled = signupEmailAlerts
                                )
                                isSubmitting = false
                                result.onSuccess { user ->
                                    onAuthSuccess(user)
                                }.onFailure { e ->
                                    errorMessage = e.message ?: "Signup failed. Please try again."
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
                                text = "SIGN UP & START (खाता बनाएं)",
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
                TextButton(
                    onClick = {
                        authAdminPinInput = ""
                        authAdminPinError = null
                        showAdminPinDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auth_admin_panel_btn")
                ) {
                    Text(
                        text = "Admin Panel 🔐",
                        style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold)
                    )
                }
                Text("•", color = TextMuted, fontSize = 11.sp)
                Text(
                    text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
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
        if (showAdminPinDialog) {
            AlertDialog(
                onDismissRequest = { showAdminPinDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GoldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Master Admin PIN", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 17.sp)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Enter 4-digit Master Admin PIN to open 51CLUB Admin Control Panel.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = authAdminPinInput,
                            onValueChange = { value ->
                                if (value.length <= 6 && value.all { it.isDigit() }) {
                                    authAdminPinInput = value
                                    authAdminPinError = null
                                }
                            },
                            label = { Text("Master PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_admin_pin_input")
                        )
                        if (authAdminPinError != null) {
                            Text(
                                text = authAdminPinError ?: "",
                                color = NeonRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (repository.verifyAdminPin(authAdminPinInput.trim())) {
                                showAdminPinDialog = false
                                authAdminPinInput = ""
                                authAdminPinError = null
                                repository.forceSyncAllUsersFromCloud()
                                onOpenAdminPanel()
                            } else {
                                authAdminPinError = "❌ Wrong Master PIN! Try again."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("auth_admin_pin_confirm_btn")
                    ) {
                        Text("Unlock Admin", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showAdminPinDialog = false },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }
    }
}
