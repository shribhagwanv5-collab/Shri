package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.CryptoCoin
import com.example.model.CryptoDualCurrencyFormatter
import com.example.model.CryptoRoiCalculator
import com.example.ui.components.BitcoinLiveMiningVideoCard
import com.example.ui.components.CctvCameraChannel
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun CctvCameraScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val allPositions by repository.cryptoPositions.collectAsState()

    val userMobile = currentUser?.mobileNumber.orEmpty()
    val activePositions = remember(allPositions, userMobile) {
        allPositions.filter { it.userMobile == userMobile && it.isActive }
    }

    var liveNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            liveNowMs = System.currentTimeMillis()
        }
    }

    val totalHashrateGh = remember(activePositions) {
        activePositions.sumOf { CryptoRoiCalculator.computeEffectiveHashrateGh(it) }
    }
    val totalLiveAccruedYield = remember(activePositions, liveNowMs) {
        activePositions.sumOf { CryptoRoiCalculator.calculateAccruedYield(it, liveNowMs) }
    }
    val usdtRateInr = CryptoCoin.USDT.baselinePriceInr
    val farmTotalTh = remember(totalHashrateGh, adminConfig.btcHashrateMultiplier) {
        (142.8 * adminConfig.btcHashrateMultiplier) + ((totalHashrateGh / 1000.0) * adminConfig.btcHashrateMultiplier)
    }

    var selectedCam by remember { mutableStateOf(CctvCameraChannel.CAM_01) }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("cctv_camera_screen")
    ) {
        // Dedicated Top Bar
        Surface(
            color = EmeraldVelvetSurface,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cctv_page_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Account",
                        tint = TextPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonRed.copy(alpha = 0.16f))
                        .border(1.dp, NeonRed.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "CCTV Camera",
                        tint = NeonRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CCTV CAMERA FOLDER",
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "ANGPT Mining Facility • 3 Live Security Feeds",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = if (adminConfig.isLiveMiningVideoEnabled) NeonRed.copy(alpha = 0.2f) else WarningOrange.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (adminConfig.isLiveMiningVideoEnabled) NeonRed else WarningOrange
                    )
                ) {
                    Text(
                        text = if (adminConfig.isLiveMiningVideoEnabled) "● REC LIVE" else "PAUSED",
                        color = if (adminConfig.isLiveMiningVideoEnabled) NeonRed else WarningOrange,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (adminConfig.isLiveMiningVideoEnabled) {
                item {
                    BitcoinLiveMiningVideoCard(
                        adminConfig = adminConfig,
                        activePositionsCount = activePositions.size,
                        totalHashrateGh = totalHashrateGh,
                        totalLiveAccruedYieldInr = totalLiveAccruedYield,
                        usdtRateInr = usdtRateInr,
                        selectedCameraChannel = selectedCam,
                        onCameraChannelChanged = { selectedCam = it }
                    )
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideocamOff,
                                contentDescription = "CCTV Paused",
                                tint = WarningOrange,
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = "CCTV FEED PAUSED BY ADMIN",
                                color = WarningOrange,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Admin ne live CCTV feed ko abhi temporarily pause kiya hai.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // CCTV Folder Directory Header
            item {
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "CCTV Camera Folder",
                                tint = GoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "CAMERA CHANNELS FOLDER",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    text = "Kisi bhi camera folder par tap karke live feed dekhein",
                                    color = TextSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${CctvCameraChannel.entries.size} CAMS",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Camera Folder Items
            items(CctvCameraChannel.entries, key = { it.name }) { cam ->
                val isSelected = selectedCam == cam
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0xFF101D2E) else DarkSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) GoldPrimary else DarkBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedCam = cam }
                        .testTag("cctv_folder_item_${cam.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    if (isSelected) GoldPrimary else DarkBorder,
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            Image(
                                painter = painterResource(id = cam.drawableRes),
                                contentDescription = cam.zoneName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = cam.camCode,
                                    color = if (isSelected) NeonGreen else GoldLight,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 8.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (isSelected) GoldPrimary else TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${cam.shortLabel} • ${cam.zoneName}",
                                    color = if (isSelected) GoldCream else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "1080p HD • ${cam.bitrateMbps} • SHA-256D Hall Stream",
                                color = TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            color = if (isSelected) NeonGreen else DarkCardSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, if (isSelected) NeonGreen else DarkBorder)
                        ) {
                            Text(
                                text = if (isSelected) "LIVE" else "VIEW",
                                color = if (isSelected) DarkBackground else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Live Mining Telemetry Summary
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("FARM CLUSTER POWER", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${String.format(Locale.US, "%.1f", farmTotalTh)} TH/s",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Your Active Rigs: ${activePositions.size}",
                                color = EmeraldAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("LIVE ACCRUED YIELD", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "+₹${String.format(Locale.US, "%.2f", totalLiveAccruedYield)}",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(totalLiveAccruedYield, usdtRateInr))} USDT",
                                color = GoldLight,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
