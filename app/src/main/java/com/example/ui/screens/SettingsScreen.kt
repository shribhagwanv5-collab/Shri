package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.GameRepository
import com.example.ui.components.ProvablyFairModal
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.BiometricAuthHelper
import com.example.util.LocalAppStrings

@Composable
fun SettingsScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit = {},
    onOpenLanguage: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val darkThemeKey by repository.darkThemeKey.collectAsState()
    val appLanguage by repository.appLanguage.collectAsState()
    val soundEnabled by repository.soundEffectsEnabled.collectAsState()
    val hapticsEnabled by repository.hapticsEnabled.collectAsState()
    val biometricLoginEnabled by repository.biometricLoginEnabled.collectAsState()
    val biometricAppLockEnabled by repository.biometricAppLockEnabled.collectAsState()
    val currentUser by repository.currentUser.collectAsState()
    val currentStyle = DarkThemeStyle.fromKey(darkThemeKey)
    val adminConfig by repository.adminConfig.collectAsState()

    var showAboutDialog by remember { mutableStateOf(false) }
    var show18PlusDialog by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    var showProvablyFairDialog by remember { mutableStateOf(false) }
    var showAdminPinDialog by remember { mutableStateOf(false) }
    var adminPinInput by remember { mutableStateOf("") }
    var adminPinError by remember { mutableStateOf<String?>(null) }
    var referCodeInput by remember { mutableStateOf("") }
    var isApplyingRefer by remember { mutableStateOf(false) }
    var referStatusMsg by remember { mutableStateOf("") }
    var referIsError by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var storageStats by remember { mutableStateOf(repository.getAppStorageStats()) }
    var storageClearedMsg by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Account",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            letterSpacing = 0.8.sp
                        )
                    )
                    Text(
                        text = "Theme Dark • 18+ Notice • About • Version",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // =====================================================================
            // 0. REFER CODE ENTRY & INVITE REWARDS SECTION
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_refer_code_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeonGreen.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CardGiftcard,
                                    contentDescription = "Refer Code",
                                    tint = NeonGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "REFER CODE & BONUS",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "1 Refer = ₹${adminConfig.defaultReferralBonus.toInt().coerceAtLeast(100)} Reward",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Surface(
                            color = GoldPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${currentUser?.totalReferrals ?: 0} REF",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // User's own refer code row
                    val myRefCode = currentUser?.referralCode ?: "SG78210"
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Your Refer Code", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = "$myRefCode  •  Earned: ₹${(currentUser?.referralEarnings ?: 0.0).toInt()}",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(myRefCode))
                                    Toast.makeText(context, "✅ Refer Code Copied: $myRefCode", Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("settings_copy_my_refer_btn")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Code", tint = GoldPrimary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }

                    HorizontalDivider(color = DarkBorder)

                    val appliedReferrer = currentUser?.referredBy.orEmpty()
                    if (appliedReferrer.isNotBlank()) {
                        Surface(
                            color = NeonGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Refer Code Applied Successfully!",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "Invited By: $appliedReferrer • Refer Count updated",
                                        color = TextPrimary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Kisi dost ka Refer Code yahan dalein (Apply karne par Refer Count & Bonus turant update hoga):",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )

                        OutlinedTextField(
                            value = referCodeInput,
                            onValueChange = {
                                referCodeInput = it.uppercase()
                                referStatusMsg = ""
                            },
                            label = { Text("Enter Refer Code / Mobile", fontSize = 12.sp) },
                            placeholder = { Text("e.g. SG12345 ya 10-digit mobile", fontSize = 12.sp) },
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
                                .testTag("settings_refer_code_input")
                        )

                        Button(
                            enabled = !isApplyingRefer && referCodeInput.isNotBlank(),
                            onClick = {
                                isApplyingRefer = true
                                referStatusMsg = ""
                                repository.applyReferralCodeInSettings(referCodeInput) { result ->
                                    isApplyingRefer = false
                                    if (result.isSuccess) {
                                        val msg = result.getOrNull() ?: "Refer Code Applied!"
                                        referIsError = false
                                        referStatusMsg = msg
                                        referCodeInput = ""
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    } else {
                                        val err = result.exceptionOrNull()?.message ?: "Invalid Refer Code"
                                        referIsError = true
                                        referStatusMsg = err
                                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_apply_refer_code_btn")
                        ) {
                            if (isApplyingRefer) {
                                CircularProgressIndicator(
                                    color = DarkBackground,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("VERIFYING REFER CODE...", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("APPLY REFER CODE & COUNT +1", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }

                        if (referStatusMsg.isNotBlank()) {
                            Text(
                                text = referStatusMsg,
                                color = if (referIsError) NeonRed else NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // 1. THEME: DARK SECTION
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_theme_dark_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GoldPrimary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DarkMode,
                                    contentDescription = "Dark Theme",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "THEME: DARK MODE",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Active: ${currentStyle.label}",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NightlightRound,
                                    contentDescription = null,
                                    tint = NeonGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "DARK ON",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Choose your preferred Dark Luxury surface tone (applies immediately across the entire app):",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    DarkThemeStyle.entries.forEach { style ->
                        val isSelected = style == currentStyle
                        Surface(
                            color = style.surfaceVariantColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) GoldPrimary else DarkBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    repository.setDarkThemeStyle(style.key)
                                    Toast.makeText(
                                        context,
                                        "🌙 Theme set to ${style.label}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .testTag("theme_option_${style.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(style.backgroundColor)
                                            .border(2.dp, GoldPrimary, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = style.label,
                                            color = if (isSelected) TextGold else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = style.subtitle,
                                            color = TextSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { repository.setDarkThemeStyle(style.key) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = GoldPrimary,
                                        unselectedColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // 1B. LANGUAGE OPTION SECTION (ENGLISH / हिंदी)
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenLanguage() }
                    .testTag("settings_language_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEF5350).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Language Option",
                                tint = Color(0xFFEF5350),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.languageOptionTitle,
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${strings.currentLabel}: ${AppLanguage.fromCode(appLanguage).nativeName}",
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = strings.changeAction,
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // =====================================================================
            // 1C. ADVANCE EXPERIENCE, AUDIO/HAPTICS & SELF-LIMIT CONTROLS
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_advance_controls_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NeonGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Advance Settings", tint = NeonGreen)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(strings.experienceControlsTitle, color = GoldLight, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("Audio FX • Haptics • Daily Deposit Self-Limit • Cloud Sync", color = TextSecondary, fontSize = 11.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isMiningOnly) "App Sound Effects" else "In-Game Sound Effects", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                if (isMiningOnly) "Mute/Unmute clicks, alerts & yield claim tones" else "Mute/Unmute reels, clicks, wins & crash tones",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = soundEnabled,
                            onCheckedChange = { enabled ->
                                repository.setSoundEffectsEnabled(enabled)
                                Toast.makeText(context, if (enabled) "🔊 Sound Effects ON" else "🔇 Sound Effects OFF", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("settings_sound_switch")
                        )
                    }

                    HorizontalDivider(color = DarkBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Haptic Vibration Feedback", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                if (isMiningOnly) "Tactile feedback on plan actions & buttons" else "Tactile feedback on spins, wins & buttons",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = hapticsEnabled,
                            onCheckedChange = { enabled ->
                                repository.setHapticsEnabled(enabled)
                                Toast.makeText(context, if (enabled) "📳 Haptics ON" else "Haptics OFF", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("settings_haptics_switch")
                        )
                    }

                    HorizontalDivider(color = DarkBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val activeLimit = currentUser?.dailyDepositLimit ?: 0.0
                        Text(
                            text = "Responsible Daily Deposit Limit: ${if (activeLimit <= 0.0) "No Limit" else "₹${activeLimit.toInt()}"}",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0.0 to "Off", 1000.0 to "₹1K", 5000.0 to "₹5K", 10000.0 to "₹10K", 25000.0 to "₹25K").forEach { (amt, label) ->
                                val selected = kotlin.math.abs(activeLimit - amt) < 1.0
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        repository.updateDailyDepositLimit(amt)
                                            .onSuccess {
                                                Toast.makeText(
                                                    context,
                                                    if (amt <= 0.0) "Daily deposit limit turned OFF" else "Daily deposit limit set to ₹${amt.toInt()}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    },
                                    label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            repository.refreshUserBalance()
                                .onSuccess { u ->
                                    Toast.makeText(context, "☁️ Synced! Balance: ₹${String.format("%.2f", u.wallet.totalBalance)}", Toast.LENGTH_SHORT).show()
                                }
                        },
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_cloud_sync_btn")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync Wallet & Cloud Settings Now", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // =====================================================================
            // 1D. BIOMETRIC FACE-ID SECURITY & PROVABLY FAIR BLOCKCHAIN AUDIT
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_security_fairness_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ChampagneGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = "Biometric & Fair Security", tint = GoldPrimary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isMiningOnly) "FACE-ID & BIOMETRIC VAULT LOCK" else "FACE-ID SECURITY & PROVABLY FAIR",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isMiningOnly) "Biometric Vault • Encrypted Cloud Wallet" else "Biometric Vault • SHA-256 Commit-Reveal Audit",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Face ID / Fingerprint Quick Login", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("1-tap biometric sign-in on Login screen", color = TextSecondary, fontSize = 10.sp)
                        }
                        Switch(
                            checked = biometricLoginEnabled,
                            onCheckedChange = { enabled ->
                                repository.setBiometricLoginEnabled(enabled)
                                Toast.makeText(context, if (enabled) "🔐 Biometric Login ON" else "Biometric Login OFF", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("settings_bio_login_switch")
                        )
                    }

                    HorizontalDivider(color = DarkBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Launch Biometric Vault Lock", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Require Face ID / Fingerprint whenever opening app", color = TextSecondary, fontSize = 10.sp)
                        }
                        Switch(
                            checked = biometricAppLockEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    BiometricAuthHelper.authenticate(
                                        context = context,
                                        title = "Enable Vault Biometric Lock",
                                        subtitle = "Verify Face ID or Fingerprint to activate App Lock",
                                        onSuccess = {
                                            repository.setBiometricAppLockEnabled(true)
                                            Toast.makeText(context, "🛡️ Biometric Vault Lock Enabled!", Toast.LENGTH_SHORT).show()
                                        },
                                        onError = { msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                } else {
                                    repository.setBiometricAppLockEnabled(false)
                                    Toast.makeText(context, "Biometric Vault Lock OFF", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.testTag("settings_bio_lock_switch")
                        )
                    }

                    if (!isMiningOnly) {
                        Button(
                            onClick = { showProvablyFairDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_provably_fair_btn")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldObsidianBg, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("OPEN PROVABLY FAIR BLOCKCHAIN AUDIT 🛡️", color = EmeraldObsidianBg, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = { showChangePasswordDialog = true },
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_change_password_btn")
                    ) {
                        Icon(Icons.Default.LockReset, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.changePasswordLabel.uppercase(), color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }

            // =====================================================================
            // 2. 18+ NOTICE (ALL) SECTION
            // =====================================================================
            Responsible18PlusNoticeCard(
                onReadFull = { show18PlusDialog = true },
                isMiningApp = isMiningOnly,
                modifier = Modifier.testTag("settings_18plus_notice_card")
            )

            // =====================================================================
            // 3. ABOUT APP SECTION
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_about_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(
                                id = if (isMiningOnly) R.drawable.app_logo else R.drawable.img_club51_logo_1795389438837
                            ),
                            contentDescription = if (isMiningOnly) "ANGPT MINING Logo" else "51CLUB Logo",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, GoldPrimary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMiningOnly) "ABOUT ANGPT MINING" else "ABOUT 51CLUB",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isMiningOnly) "Luxury Bitcoin Cloud Mining & ROI Vault" else "India's #1 Luxury Gaming & Sports Hub",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isMiningOnly) {
                            "ANGPT MINING is a luxury crypto cloud mining & investment platform supporting BTC, USDT, SOL, ETH, BNB, and XRP with Live APY Bitcoin Mining, Normal, VIP (16% 180D), Daily (₹2,900–₹9,500), 60-Day & 90-Day ROI contracts in both ₹ INR and USDT — complete with 24x7 UPI deposits, live ROI calculator, and 3% GST account payouts."
                        } else {
                            "51CLUB is a luxury mobile entertainment platform featuring 45+ certified games including Aviator, Wingo, Teen Patti, Dragon vs Tiger, Live Cricket, Ludo, K3, 5D, and VIP Level 1–10 rewards — complete with 24x7 UPI deposits, provably fair RNG verification, and instant payouts."
                        },
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "📩 Official Support & Wallet Desk: ${adminConfig.adminAlertGmail.ifBlank { "techboy8416@gmail.com" }}",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Text(
                                text = if (isMiningOnly) {
                                    "🛡️ Security: Biometric Vault Lock • Encrypted Cloud Wallet"
                                } else {
                                    "🛡️ Fairness: ISO 27001 Certified RNG • Encrypted Cloud Wallet"
                                },
                                color = NeonGreen,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAboutDialog = true },
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_about_details_btn")
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = GoldLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("About Details", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = onOpenSupport,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_contact_support_btn")
                        ) {
                            Icon(Icons.Default.SupportAgent, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("24x7 Support", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }

            // =====================================================================
            // 3.5. MASTER ADMIN CONTROL PANEL (PIN PROTECTED)
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_admin_panel_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GoldPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Master Admin Panel",
                                tint = GoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MASTER ADMIN CONTROL",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Live Games, Wingo/Aviator Rig, Approvals & Balances (PIN Protected)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            adminPinInput = ""
                            adminPinError = null
                            showAdminPinDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_open_admin_btn")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("OPEN MASTER ADMIN PANEL 🔐", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }

            // =====================================================================
            // 3.8. STORAGE & CACHE OPTIMIZER SECTION
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_storage_optimizer_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NeonGreen.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = "Storage & Cache Optimizer",
                                tint = NeonGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "STORAGE & CACHE OPTIMIZER",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "Cache: %.2f MB • App Data: %.2f MB",
                                    storageStats.cacheMb,
                                    storageStats.prefsMb
                                ),
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Image cache, old PDF/CSV exports aur heavy cached receipts saaf karke phone storage halka rakhein (Wallet balance surakshit rahega).",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )

                    if (!storageClearedMsg.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = storageClearedMsg ?: "",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            val freedBytes = repository.clearAppStorageCache()
                            storageStats = repository.getAppStorageStats()
                            val freedKb = freedBytes / 1024.0
                            val msg = if (freedKb >= 1024.0) {
                                String.format(java.util.Locale.US, "Storage Cleaned: %.2f MB freed", freedKb / 1024.0)
                            } else {
                                String.format(java.util.Locale.US, "Cache Cleaned (%.0f KB freed)", freedKb)
                            }
                            storageClearedMsg = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.8f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_clear_cache_btn")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CLEAR CACHE & FREE STORAGE", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }

            // =====================================================================
            // 4. VERSION & BUILD INFO SECTION
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showVersionDialog = true }
                    .testTag("settings_version_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RoyalBlue.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NewReleases,
                                    contentDescription = "App Version",
                                    tint = RoyalBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "APP VERSION & BUILD",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "LATEST",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Package ID", color = TextSecondary, fontSize = 11.sp)
                        Text(BuildConfig.APPLICATION_ID, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Theme Engine", color = TextSecondary, fontSize = 11.sp)
                        Text("Dark (${currentStyle.label})", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showVersionDialog = true },
                        border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_version_changelog_btn")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Version & Release Notes", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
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
    if (showProvablyFairDialog) {
        ProvablyFairModal(
            repository = repository,
            onDismiss = { showProvablyFairDialog = false }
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
                        value = adminPinInput,
                        onValueChange = { value ->
                            if (value.length <= 6 && value.all { it.isDigit() }) {
                                adminPinInput = value
                                adminPinError = null
                            }
                        },
                        label = { Text("Master PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_admin_pin_input")
                    )
                    if (adminPinError != null) {
                        Text(
                            text = adminPinError ?: "",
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
                        if (repository.verifyAdminPin(adminPinInput.trim())) {
                            showAdminPinDialog = false
                            adminPinInput = ""
                            adminPinError = null
                            repository.forceSyncAllUsersFromCloud()
                            onOpenAdminPanel()
                        } else {
                            adminPinError = "❌ Wrong Master PIN! Try again."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("settings_admin_pin_confirm_btn")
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

    if (showChangePasswordDialog && currentUser != null) {
        ChangePasswordDialog(
            repository = repository,
            titleText = strings.changePasswordLabel,
            onDismiss = { showChangePasswordDialog = false },
            onPasswordUpdated = {
                showChangePasswordDialog = false
                Toast.makeText(context, "✅ Password successfully updated!", Toast.LENGTH_LONG).show()
            }
        )
    }
}

@Composable
fun Responsible18PlusNoticeCard(
    onReadFull: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isMiningApp: Boolean = false
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(listOf(NeonRed.copy(alpha = 0.75f), WarningOrange.copy(alpha = 0.7f)))
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onReadFull() }
    ) {
        Column(modifier = Modifier.padding(if (compact) 12.dp else 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 34.dp else 40.dp)
                            .clip(CircleShape)
                            .background(NeonRed.copy(alpha = 0.2f))
                            .border(1.5.dp, NeonRed, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "18+",
                            color = NeonRed,
                            fontWeight = FontWeight.Black,
                            fontSize = if (compact) 11.sp else 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isMiningApp) "18+ INVESTMENT & VAULT NOTICE" else "18+ NOTICE & RESPONSIBLE PLAY (ALL GAMES)",
                            color = WarningOrange,
                            fontWeight = FontWeight.Black,
                            fontSize = if (compact) 11.sp else 13.sp
                        )
                        Text(
                            text = if (isMiningApp) "Strictly 18+ Adults Only • Invest Responsibly" else "Strictly 18+ Adults Only • Play Responsibly",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }

                Surface(
                    color = NeonRed.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "NOTICE",
                        color = NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isMiningApp) {
                    "This application is strictly for adults aged 18 years and older. Digital asset mining and investment plans involve financial risk — always allocate responsibly within your budget limits."
                } else {
                    "This application is strictly for adults aged 18 years and older. All games may involve financial risk — always play responsibly and within your personal budget limits. Access by users under 18 is strictly prohibited."
                },
                color = TextPrimary.copy(alpha = 0.9f),
                fontSize = if (compact) 10.sp else 12.sp,
                lineHeight = if (compact) 14.sp else 17.sp
            )

            if (!compact) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onReadFull,
                    border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Read Full 18+ Notice & Rules", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun Responsible18PlusDialog(
    onDismiss: () -> Unit,
    isMiningApp: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = NeonRed.copy(alpha = 0.2f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, NeonRed)
                ) {
                    Text(
                        text = "18+",
                        color = NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isMiningApp) "18+ Mining & Vault Notice" else "18+ Responsible Gaming Notice",
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isMiningApp) {
                        "1. Age Restriction (18+ Only): All mining plans, wallet deposits, and account payouts on this platform are strictly restricted to adult users aged 18 years or older."
                    } else {
                        "1. Age Restriction (18+ Only): All 41+ games, wallet deposits, and withdrawals on this platform are strictly restricted to adult users aged 18 years or older."
                    },
                    color = TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Text(
                    text = if (isMiningApp) {
                        "2. Financial Risk Warning: Crypto mining and market valuations fluctuate. Allocate only what fits comfortably within your personal financial limits."
                    } else {
                        "2. Financial Risk Warning: Gaming involves both winning and losing and carries the risk of financial loss or habit formation. Please play carefully and always stay within your budget limits."
                    },
                    color = TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Text(
                    text = if (isMiningApp) {
                        "3. Ledger Security & Payout GST: All mining contracts are protected with Biometric Vault Lock, tamper-proof ledger IDs, and 3% GST applies solely on Account Payouts."
                    } else {
                        "3. Fair Play & Certified RNG: This platform follows ISO 27001 certified RNG fairness standards, transparent bet history, and tamper-proof ledger records."
                    },
                    color = NeonGreen,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Text(
                    text = "4. Jurisdiction Compliance: Follow applicable local regulations for digital assets, wallet deposits, and payouts in your region.",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier.height(48.dp)
            ) {
                Text("I Understand (18+)", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        }
    )
}

@Composable
fun AboutAppDialog(
    onDismiss: () -> Unit,
    isAdminApp: Boolean = false,
    isMiningApp: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = when {
                    isAdminApp -> "About 51CLUB Admin"
                    isMiningApp -> "About ANGPT MINING"
                    else -> "About 51CLUB"
                },
                fontWeight = FontWeight.Black,
                color = GoldPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = when {
                        isAdminApp ->
                            "51CLUB Admin Panel is a real-time cloud control suite for managing live games, VIP rewards, Deposit/Withdrawal approvals, banners, promo codes, and user wallets."
                        isMiningApp ->
                            "ANGPT MINING is a luxury Bitcoin & Crypto cloud mining platform featuring Live APY Mining Video, Normal, VIP, 60-Day, 90-Day, and 180-Day ROI contracts in both ₹ INR and USDT."
                        else ->
                            "51CLUB is a luxury mobile gaming platform featuring 45+ live games including Aviator, Wingo, Teen Patti, Dragon vs Tiger, Ludo, Cricket, Slots, and VIP Level rewards with instant UPI payouts."
                    },
                    color = TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                HorizontalDivider(color = DarkBorder)
                if (isMiningApp) {
                    Text("• Supported Assets: BTC, USDT, SOL, ETH, BNB & XRP", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("• Contracts: Normal, VIP (16% 180D), 60D, 90D & Daily Plans", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text("• Total Games: 40 Luxury Playable Titles", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("• VIP Tiers: Levels 1 to 10 (Up to ₹16,90,000 Level-Up & ₹6,90,000 Monthly)", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Text("• Support & Alerts Email: techboy8416@gmail.com", color = TextSecondary, fontSize = 11.sp)
                Text("• Theme: Luxury 24K Gold & Dark Mode", color = TextSecondary, fontSize = 11.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        }
    )
}

@Composable
fun VersionInfoDialog(
    onDismiss: () -> Unit,
    isAdminApp: Boolean = false,
    isMiningApp: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Version & Build Info", fontWeight = FontWeight.Black, color = GoldPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = when {
                                isAdminApp -> "51CLUB Admin"
                                isMiningApp -> "ANGPT MINING"
                                else -> "51CLUB"
                            },
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Package: ${BuildConfig.APPLICATION_ID}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Theme: Dark Luxury Active",
                            color = TextPrimary,
                            fontSize = 11.sp
                        )
                    }
                }
                Text("Latest Highlights:", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                if (isMiningApp) {
                    Text("• ANGPT MINING Vault with APY Live Bitcoin Mining Video", color = TextPrimary, fontSize = 11.sp)
                    Text("• 60-Day, 90-Day, Daily (₹2,900–₹9,500) & ₹95,000 180-Day 16% Plans", color = TextPrimary, fontSize = 11.sp)
                    Text("• Live ROI Calculator, Biometric Lock & 3% Payout GST Gateway", color = TextPrimary, fontSize = 11.sp)
                } else {
                    Text("• 45+ Luxury Playable Games (Aviator, Wingo, Teen Patti, Ludo, Slots)", color = TextPrimary, fontSize = 11.sp)
                    Text("• VIP Club Levels 1–10, Safe Vault 0.1% Daily Interest & 7-Day Streak", color = TextPrimary, fontSize = 11.sp)
                    Text("• Provably Fair SHA-256 Audit, Biometric Vault Lock & Instant UPI Gateway", color = TextPrimary, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier.height(48.dp)
            ) {
                Text("OK", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        }
    )
}

@Composable
private fun ChangePasswordDialog(
    repository: GameRepository,
    titleText: String,
    onDismiss: () -> Unit,
    onPasswordUpdated: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val user = currentUser ?: return

    var forgotMode by remember { mutableStateOf(false) }
    var currentPwd by remember { mutableStateOf("") }
    var verifyIdentityInput by remember { mutableStateOf("") }
    var identityVerified by remember { mutableStateOf(false) }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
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
                if (!forgotMode) {
                    OutlinedTextField(
                        value = currentPwd,
                        onValueChange = {
                            currentPwd = it
                            dialogError = null
                        },
                        label = { Text("Current Password / PIN") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary) },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_current_password_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                forgotMode = true
                                identityVerified = false
                                dialogError = null
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_forgot_current_pwd_btn")
                        ) {
                            Text("Current Password bhool gaye? Verify & Reset", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (!identityVerified) {
                    Text(
                        text = "Apna Registered Name, Gmail ID, ya Game ID (${user.id.take(3)}***) daalkar verify karein:",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = verifyIdentityInput,
                        onValueChange = {
                            verifyIdentityInput = it
                            dialogError = null
                        },
                        label = { Text("Registered Name / Gmail / Game ID") },
                        leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = GoldPrimary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            BiometricAuthHelper.authenticate(
                                context = context,
                                title = "Verify Ownership",
                                subtitle = "Use Face ID / Fingerprint to reset password",
                                onSuccess = { identityVerified = true },
                                onError = { err -> dialogError = err }
                            )
                        },
                        border = BorderStroke(1.dp, EmeraldAccent),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = EmeraldAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("OR VERIFY WITH BIOMETRICS", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                } else {
                    Text("✅ Verified! Ab naya Password / PIN set karein:", color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                if (!forgotMode || identityVerified) {
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = {
                            newPwd = it
                            dialogError = null
                        },
                        label = { Text("New Password / PIN (Min 4 chars)") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary) },
                        trailingIcon = {
                            IconButton(onClick = { showPasswords = !showPasswords }) {
                                Icon(
                                    if (showPasswords) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_new_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = {
                            confirmPwd = it
                            dialogError = null
                        },
                        label = { Text("Confirm New Password / PIN") },
                        leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null, tint = GoldPrimary) },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_confirm_password_input")
                    )
                }

                if (dialogError != null) {
                    Text(dialogError!!, color = NeonRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    dialogError = null
                    if (forgotMode && !identityVerified) {
                        repository.verifyAccountOwnershipForReset(user.mobileNumber, verifyIdentityInput)
                            .onSuccess { identityVerified = true }
                            .onFailure { dialogError = it.message ?: "Verification failed" }
                        return@Button
                    }
                    val trimmedNew = newPwd.trim()
                    if (trimmedNew.length < 4) {
                        dialogError = "New Password/PIN must be at least 4 characters"
                        return@Button
                    }
                    if (trimmedNew != confirmPwd.trim()) {
                        dialogError = "Passwords do not match"
                        return@Button
                    }
                    val res = if (forgotMode) {
                        repository.resetUserPassword(user.mobileNumber, trimmedNew)
                    } else {
                        repository.changeLoggedInUserPassword(currentPwd, trimmedNew)
                    }
                    res.onSuccess { onPasswordUpdated() }
                        .onFailure { dialogError = it.message ?: "Failed to update password" }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("settings_password_confirm_btn")
            ) {
                Text(
                    text = if (forgotMode && !identityVerified) "Verify" else "Save Password",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

