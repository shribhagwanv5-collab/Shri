package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.ui.components.PaymentRingtoneLiveBanner
import com.example.ui.components.PlayerGameAlertLiveBanner
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.theme.*
import com.example.util.LuxuryImageLoader
import com.example.util.PaymentRingtonePlayer
import com.example.util.configureAppCheck
import kotlinx.coroutines.launch

class MasterAdminActivity : ComponentActivity() {
    private var adminRepo: GameRepository? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LuxuryImageLoader.ensureInitialized(applicationContext)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val repository = GameRepository.getInstance(applicationContext)
        adminRepo = repository
        repository.setAdminMonitorMode(true)
        com.example.service.AdminPaymentMonitorService.startIfAdminApp(this)
        repository.forceSyncAllUsersFromCloud()

        setContent {
            val darkThemeKey by repository.darkThemeKey.collectAsState()
            val themeStyle = DarkThemeStyle.fromKey(darkThemeKey)
            MyApplicationTheme(darkTheme = true, themeStyle = themeStyle) {
                MasterAdminAppRoot(
                    repository = repository,
                    onExit = { finish() },
                    onLaunchGameApp = {
                        val launchIntent = packageManager.getLaunchIntentForPackage("com.aistudio.ganeshgames.v2")
                            ?: packageManager.getLaunchIntentForPackage("com.aistudio.angptmining.m1")
                            ?: packageManager.getLaunchIntentForPackage("com.aistudio.miningvault.m1")
                            ?: packageManager.getLaunchIntentForPackage("com.aistudio.ganeshgames.v3")
                        if (launchIntent != null) {
                            launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            startActivity(launchIntent)
                        } else {
                            android.widget.Toast.makeText(
                                this,
                                "51CLUB app not installed on this device yet.",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        if (!BuildConfig.APPLICATION_ID.contains("admin", ignoreCase = true)) {
            adminRepo?.setAdminMonitorMode(false)
            adminRepo?.refreshUserBalance()
        }
        super.onDestroy()
    }
}

@Composable
fun MasterAdminAppRoot(
    repository: GameRepository,
    onExit: () -> Unit,
    onLaunchGameApp: () -> Unit
) {
    var isAuthenticated by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val latestPaymentAlert by repository.latestPaymentAlert.collectAsState()
    val latestPlayerGameAlert by repository.latestPlayerGameAlert.collectAsState()
    val isRingtonePlaying by PaymentRingtonePlayer.isPlaying.collectAsState()

    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.example.service.AdminPaymentMonitorService.startIfAdminApp(context)
        }
    }

    LaunchedEffect(repository) {
        PaymentRingtonePlayer.refreshConfig(context)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            com.example.BuildConfig.APPLICATION_ID.contains("admin", ignoreCase = true)
        ) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        com.example.service.AdminPaymentMonitorService.startIfAdminApp(context)
        launch {
            repository.paymentRingtoneEvents.collect { evt ->
                PaymentRingtonePlayer.playPaymentRingtone(context, eventId = evt.eventId)
            }
        }
        launch {
            repository.playerGameAlertEvents.collect { evt ->
                PaymentRingtonePlayer.playPlayerGameAlertRingtone(context, eventId = evt.eventId)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (!isAuthenticated) {
                // Admin PIN Security Gate
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(20.dp),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.verticalGradient(listOf(GoldPrimary, DarkBorder))
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(GoldPrimary, NeonRedDark))
                                    )
                                    .border(2.dp, GoldPrimary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Admin Gate",
                                    tint = DarkBackground,
                                    modifier = Modifier.size(40.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "51CLUB MASTER ADMIN",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    letterSpacing = 1.sp
                                )
                            )

                            Text(
                                text = "Enter 4-Digit Master Security PIN",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { if (it.length <= 4) pinInput = it },
                                label = { Text("Master PIN") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = GoldPrimary)
                                },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldPrimary,
                                    focusedLabelColor = GoldPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_pin_input")
                            )

                            if (pinError != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = pinError ?: "",
                                    color = NeonRed,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            Button(
                                onClick = {
                                    if (repository.verifyAdminPin(pinInput)) {
                                        isAuthenticated = true
                                        pinError = null
                                    } else {
                                        val lockSecs = repository.getAdminLockoutRemainingSeconds()
                                        pinError = if (lockSecs > 0) {
                                            "Too many failed attempts! Locked for ${lockSecs}s."
                                        } else {
                                            "Incorrect Master PIN. Please try again."
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("admin_unlock_btn")
                            ) {
                                Text(
                                    text = "UNLOCK ADMIN PANEL",
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = DarkBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            // Shortcut to Player Game App
                            OutlinedButton(
                                onClick = onLaunchGameApp,
                                border = ButtonDefaults.outlinedButtonBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.5f)))),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Memory, contentDescription = null, tint = GoldLight)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open 51CLUB App", color = TextPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                // Authenticated Admin Dashboard
                AdminPanelScreen(
                    repository = repository,
                    onExitAdmin = onExit
                )
            }

            val activePaymentAlert = latestPaymentAlert
            val activeGameAlert = latestPlayerGameAlert
            if (activePaymentAlert != null || activeGameAlert != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    if (activePaymentAlert != null) {
                        PaymentRingtoneLiveBanner(
                            event = activePaymentAlert,
                            isPlaying = isRingtonePlaying,
                            onStopAndDismiss = {
                                PaymentRingtonePlayer.stop()
                                repository.dismissLatestPaymentAlert()
                            }
                        )
                    }
                    if (activeGameAlert != null) {
                        PlayerGameAlertLiveBanner(
                            event = activeGameAlert,
                            isPlaying = isRingtonePlaying,
                            onStopAndDismiss = {
                                PaymentRingtonePlayer.stop()
                                repository.dismissLatestPlayerGameAlert()
                            }
                        )
                    }
                }
            }
        }
    }
}
