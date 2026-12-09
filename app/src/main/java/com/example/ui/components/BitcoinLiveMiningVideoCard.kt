package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.model.AdminConfig
import com.example.model.CryptoDualCurrencyFormatter
import com.example.ui.theme.*
import com.example.util.SecurityCryptoHelper
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

private enum class BitcoinMiningFeedMode { LIVE_CCTV_RECORDER, LIVE_VIDEO_STREAM }

enum class CctvCameraChannel(
    val shortLabel: String,
    val camCode: String,
    val zoneName: String,
    val drawableRes: Int,
    val bitrateMbps: String
) {
    CAM_01("CAM 1", "CAM-01", "HALL-A ASIC RACKS", R.drawable.btc_cctv_cam1_1795589897997, "5.4 Mbps"),
    CAM_02("CAM 2", "CAM-02", "RACK-B4 FANS & HASHBOARD", R.drawable.btc_cctv_cam2_1795589899387, "6.1 Mbps"),
    CAM_03("CAM 3", "CAM-03", "IMMERSION COOLING BAY", R.drawable.btc_cctv_cam3_1795589899584, "4.9 Mbps")
}

@Composable
fun BitcoinLiveMiningVideoCard(
    adminConfig: AdminConfig,
    activePositionsCount: Int,
    totalHashrateGh: Double,
    totalLiveAccruedYieldInr: Double,
    usdtRateInr: Double,
    modifier: Modifier = Modifier,
    selectedCameraChannel: CctvCameraChannel? = null,
    onCameraChannelChanged: ((CctvCameraChannel) -> Unit)? = null
) {
    if (!adminConfig.isLiveMiningVideoEnabled) {
        return
    }

    val context = LocalContext.current
    var feedMode by remember { mutableStateOf(BitcoinMiningFeedMode.LIVE_CCTV_RECORDER) }
    var selectedChannelIndex by remember { mutableIntStateOf(0) }

    val effectiveApy = if (adminConfig.btcMiningApyPct > 0.0) {
        adminConfig.btcMiningApyPct
    } else {
        adminConfig.cryptoMonthlyReturnPct * 12.0
    }
    val effectiveHashrateTh = remember(totalHashrateGh, adminConfig.btcHashrateMultiplier) {
        val baseFarmTh = 142.8 * adminConfig.btcHashrateMultiplier
        val userTh = (totalHashrateGh / 1000.0) * adminConfig.btcHashrateMultiplier
        baseFarmTh + userTh
    }

    val streamChannels = remember(adminConfig.btcLiveStreamUrl) {
        listOf(
            "Farm 4K Live" to adminConfig.btcLiveStreamUrl.ifBlank {
                "https://m.youtube.com/results?search_query=bitcoin+mining+farm+live+4k"
            },
            "Mempool Blocks" to "https://mempool.space/",
            "BTC Live Chart" to "https://www.tradingview.com/chart/?symbol=BINANCE:BTCUSDT"
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF060B14)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.3.dp, LuxuryBrushes.goldBezelHorizontal),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bitcoin_live_mining_video_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Broadcast Control Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B1422))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "ANGPT MINING",
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .border(1.dp, GoldPrimary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Live CCTV Mining Feed",
                                tint = NeonRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "LIVE BTC MINING CCTV",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "APY ${String.format(Locale.US, "%.0f", effectiveApy)}% • ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}%/Mo",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(
                        color = if (feedMode == BitcoinMiningFeedMode.LIVE_CCTV_RECORDER) NeonRed else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clickable { feedMode = BitcoinMiningFeedMode.LIVE_CCTV_RECORDER }
                            .testTag("btc_video_mode_asic_tv")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = null,
                                tint = if (feedMode == BitcoinMiningFeedMode.LIVE_CCTV_RECORDER) Color.White else NeonRed,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Live CCTV",
                                color = if (feedMode == BitcoinMiningFeedMode.LIVE_CCTV_RECORDER) Color.White else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Surface(
                        color = if (feedMode == BitcoinMiningFeedMode.LIVE_VIDEO_STREAM) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clickable { feedMode = BitcoinMiningFeedMode.LIVE_VIDEO_STREAM }
                            .testTag("btc_video_mode_web_stream")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = "Watch Live Mining Video",
                                tint = if (feedMode == BitcoinMiningFeedMode.LIVE_VIDEO_STREAM) DarkBackground else GoldLight,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Web Feed",
                                color = if (feedMode == BitcoinMiningFeedMode.LIVE_VIDEO_STREAM) DarkBackground else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            if (feedMode == BitcoinMiningFeedMode.LIVE_CCTV_RECORDER) {
                CctvMiningFacilityRecorderView(
                    adminConfig = adminConfig,
                    effectiveApy = effectiveApy,
                    effectiveHashrateTh = effectiveHashrateTh,
                    activePositionsCount = activePositionsCount,
                    totalLiveAccruedYieldInr = totalLiveAccruedYieldInr,
                    usdtRateInr = usdtRateInr,
                    externalSelectedCam = selectedCameraChannel,
                    onCamSelected = onCameraChannelChanged
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0A111D))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            streamChannels.forEachIndexed { idx, (label, _) ->
                                val isSel = selectedChannelIndex == idx
                                Surface(
                                    color = if (isSel) GoldPrimary.copy(alpha = 0.22f) else DarkSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (isSel) GoldPrimary else DarkBorder),
                                    modifier = Modifier.clickable { selectedChannelIndex = idx }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSel) GoldLight else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                val targetUrl = streamChannels[selectedChannelIndex].second
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = "Open Stream in Browser",
                                tint = GoldLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    BitcoinLiveStreamWebView(
                        url = streamChannels[selectedChannelIndex].second,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(225.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CctvMiningFacilityRecorderView(
    adminConfig: AdminConfig,
    effectiveApy: Double,
    effectiveHashrateTh: Double,
    activePositionsCount: Int,
    totalLiveAccruedYieldInr: Double,
    usdtRateInr: Double,
    externalSelectedCam: CctvCameraChannel? = null,
    onCamSelected: ((CctvCameraChannel) -> Unit)? = null
) {
    var autoPatrol by remember { mutableStateOf(externalSelectedCam == null) }
    var isQuadView by remember { mutableStateOf(false) }
    var isNightVision by remember { mutableStateOf(false) }
    var selectedCam by remember { mutableStateOf(externalSelectedCam ?: CctvCameraChannel.CAM_01) }

    LaunchedEffect(externalSelectedCam) {
        if (externalSelectedCam != null && externalSelectedCam != selectedCam) {
            selectedCam = externalSelectedCam
            autoPatrol = false
            isQuadView = false
        }
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var recSeconds by remember { mutableIntStateOf(5068) } // starts at 01:24:28 like ongoing 24x7 DVR stream
    var hashTick by remember { mutableIntStateOf(0) }
    var blinkPhase by remember { mutableIntStateOf(0) }

    val dateTimeFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }

    val liveHashes = remember {
        listOf(
            "00000000000000000002a7f9c4e1... ✓ BLOCK CONFIRMED",
            "000000000000000000018b3d7a02... ✓ SHARE ACCEPTED",
            "000000000000000000049c61e8b0... ✓ APY POOL SYNCED",
            "00000000000000000000f5a12c79... ✓ REWARD CREDITED"
        )
    }

    // 1-second DVR clock, frame counter & auto-patrol camera switching every 9s
    LaunchedEffect(autoPatrol, isQuadView) {
        var tick = 0
        while (true) {
            delay(500L)
            nowMs = System.currentTimeMillis()
            blinkPhase = (blinkPhase + 1) % 60
            if (blinkPhase % 2 == 0) {
                recSeconds += 1
                tick += 1
                if (tick % 2 == 0) {
                    hashTick = (hashTick + 1) % liveHashes.size
                }
                if (autoPatrol && !isQuadView && tick % 9 == 0) {
                    val cams = CctvCameraChannel.entries
                    val next = cams[(selectedCam.ordinal + 1) % cams.size]
                    selectedCam = next
                    onCamSelected?.invoke(next)
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cctvMotion")
    val ptzPanFraction by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ptzPan"
    )
    val ptzZoomFraction by infiniteTransition.animateFloat(
        initialValue = 1.07f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9500, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ptzZoom"
    )
    val ledBlinkAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ledBlink"
    )

    val nightVisionFilter = remember(isNightVision) {
        if (!isNightVision) {
            null
        } else {
            val matrix = ColorMatrix(
                floatArrayOf(
                    0.15f, 0.25f, 0.08f, 0f, 0f,
                    0.32f, 0.88f, 0.25f, 0f, 18f,
                    0.12f, 0.30f, 0.14f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ColorFilter.colorMatrix(matrix)
        }
    }

    val recTimeLabel = remember(recSeconds) {
        val h = recSeconds / 3600
        val m = (recSeconds % 3600) / 60
        val s = recSeconds % 60
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    val liveClockStr = remember(nowMs) { dateTimeFmt.format(Date(nowMs)) }
    val recDotVisible = (blinkPhase % 2 == 0)

    Column(modifier = Modifier.fillMaxWidth()) {
        // CCTV DVR Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.5f)
                .background(Color.Black)
                .clipToBounds()
                .testTag("cctv_camera_viewport")
        ) {
            if (isQuadView) {
                // 2x2 Security Multi-Camera Quad Monitor
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CctvQuadCell(
                            cam = CctvCameraChannel.CAM_01,
                            liveClockStr = liveClockStr,
                            colorFilter = nightVisionFilter,
                            panOffset = ptzPanFraction * 8f,
                            ledBlinkAlpha = ledBlinkAlpha,
                            onClick = {
                                isQuadView = false
                                autoPatrol = false
                                selectedCam = CctvCameraChannel.CAM_01
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        CctvQuadCell(
                            cam = CctvCameraChannel.CAM_02,
                            liveClockStr = liveClockStr,
                            colorFilter = nightVisionFilter,
                            panOffset = -ptzPanFraction * 7f,
                            ledBlinkAlpha = 1.25f - ledBlinkAlpha,
                            onClick = {
                                isQuadView = false
                                autoPatrol = false
                                selectedCam = CctvCameraChannel.CAM_02
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CctvQuadCell(
                            cam = CctvCameraChannel.CAM_03,
                            liveClockStr = liveClockStr,
                            colorFilter = nightVisionFilter,
                            panOffset = ptzPanFraction * 6f,
                            ledBlinkAlpha = ledBlinkAlpha,
                            onClick = {
                                isQuadView = false
                                autoPatrol = false
                                selectedCam = CctvCameraChannel.CAM_03
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        // CH-04 Live Rack Telemetry Monitor Cell
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFF040D0B))
                                .border(0.8.dp, EmeraldAccent.copy(alpha = 0.55f))
                                .padding(8.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = "CH-04 • FARM TELEMETRY",
                                    color = NeonGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 8.5.sp
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", effectiveHashrateTh)} TH/s\nAPY ${String.format(Locale.US, "%.0f", effectiveApy)}%\nASIC Temp: 58.2°C\nFans: 6200 RPM",
                                    color = GoldLight,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp
                                )
                                Text(
                                    text = "SHA-256D: SYNC OK",
                                    color = EmeraldAccent,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                }
            } else {
                // Fullscreen Photorealistic Single-Camera PTZ Security Feed
                Crossfade(targetState = selectedCam, label = "cctvCamCrossfade") { cam ->
                    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        Image(
                            painter = painterResource(id = cam.drawableRes),
                            contentDescription = "${cam.camCode} ${cam.zoneName}",
                            contentScale = ContentScale.Crop,
                            colorFilter = nightVisionFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = ptzZoomFraction
                                    scaleY = ptzZoomFraction
                                    translationX = ptzPanFraction * 18f
                                    translationY = sin(ptzPanFraction * 1.5f) * 8f
                                }
                        )

                        // Realistic pulsing hardware LEDs, scanlines, and lens vignette over the photo
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Subtle horizontal CCTV scanlines
                            val scanStep = 4.dp.toPx()
                            var y = 0f
                            while (y < h) {
                                drawLine(
                                    color = Color.Black.copy(alpha = 0.14f),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1f
                                )
                                y += scanStep
                            }

                            // Blinking green/amber ASIC rack activity LEDs matching camera zone
                            val ledPoints = when (cam) {
                                CctvCameraChannel.CAM_01 -> listOf(
                                    Offset(w * 0.14f, h * 0.62f) to NeonGreen,
                                    Offset(w * 0.24f, h * 0.68f) to GoldPrimary,
                                    Offset(w * 0.72f, h * 0.64f) to NeonGreen,
                                    Offset(w * 0.85f, h * 0.72f) to GoldPrimary
                                )
                                CctvCameraChannel.CAM_02 -> listOf(
                                    Offset(w * 0.34f, h * 0.56f) to NeonGreen,
                                    Offset(w * 0.52f, h * 0.54f) to NeonGreen,
                                    Offset(w * 0.60f, h * 0.54f) to GoldPrimary,
                                    Offset(w * 0.44f, h * 0.74f) to NeonGreen
                                )
                                CctvCameraChannel.CAM_03 -> listOf(
                                    Offset(w * 0.26f, h * 0.65f) to EmeraldAccent,
                                    Offset(w * 0.40f, h * 0.57f) to GoldPrimary,
                                    Offset(w * 0.78f, h * 0.62f) to NeonGreen
                                )
                            }
                            ledPoints.forEachIndexed { i, (pt, clr) ->
                                val a = if (i % 2 == 0) ledBlinkAlpha else (1.25f - ledBlinkAlpha).coerceIn(0.2f, 1f)
                                drawCircle(
                                    color = clr.copy(alpha = a * 0.75f),
                                    radius = 5.dp.toPx(),
                                    center = pt
                                )
                            }

                            // Security camera corner framing L-brackets
                            val pad = 10.dp.toPx()
                            val arm = 16.dp.toPx()
                            val bracketColor = Color.White.copy(alpha = 0.55f)
                            val strokeW = 1.6.dp.toPx()
                            // Top-left
                            drawLine(bracketColor, Offset(pad, pad), Offset(pad + arm, pad), strokeW)
                            drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + arm), strokeW)
                            // Top-right
                            drawLine(bracketColor, Offset(w - pad - arm, pad), Offset(w - pad, pad), strokeW)
                            drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad, pad + arm), strokeW)
                            // Bottom-left
                            drawLine(bracketColor, Offset(pad, h - pad - arm), Offset(pad, h - pad), strokeW)
                            drawLine(bracketColor, Offset(pad, h - pad), Offset(pad + arm, h - pad), strokeW)
                            // Bottom-right
                            drawLine(bracketColor, Offset(w - pad - arm, h - pad), Offset(w - pad, h - pad), strokeW)
                            drawLine(bracketColor, Offset(w - pad, h - pad - arm), Offset(w - pad, h - pad), strokeW)
                        }
                    }
                }
            }

            // Top-Left CCTV REC Badge + Camera ID OSD
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, if (adminConfig.isCryptoMiningEnabled) NeonRed.copy(alpha = 0.8f) else WarningOrange)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (!adminConfig.isCryptoMiningEnabled) WarningOrange
                                    else if (recDotVisible) NeonRed
                                    else Color.Transparent
                                )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (adminConfig.isCryptoMiningEnabled) "REC $recTimeLabel" else "PAUSED",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp
                        )
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(5.dp)
                ) {
                    Text(
                        text = if (isQuadView) "4-CH DVR • ALL CAMS" else "${selectedCam.camCode} • ${selectedCam.zoneName}",
                        color = GoldLight,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            // Top-Right Solid DVR Date-Time Clock + Bitrate/Temp Pill
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Surface(
                    color = Color(0xFF05080F).copy(alpha = 0.92f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "$liveClockStr IST",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.8.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    color = Color(0xFF081220).copy(alpha = 0.86f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(0.8.dp, EmeraldAccent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "⚡ ${String.format(Locale.US, "%.1f", effectiveHashrateTh)} TH/s • 58°C",
                        color = NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 8.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Bottom DVR Telemetry & Hash Stream Strip inside viewport
            if (!isQuadView) {
                Surface(
                    color = Color(0xFF050A12).copy(alpha = 0.84f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = "1080p 30FPS • ${selectedCam.bitrateMbps} • SHA-256D: ${liveHashes[hashTick]}",
                        color = NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Interactive CCTV Camera Switcher & Recorder Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A111D))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CctvControlPill(
                label = if (autoPatrol) "Patrol ON" else "Patrol",
                selected = autoPatrol && !isQuadView,
                accentColor = NeonGreen,
                onClick = {
                    isQuadView = false
                    autoPatrol = !autoPatrol
                },
                testTag = "cctv_patrol_btn"
            )
            CctvCameraChannel.entries.forEach { cam ->
                CctvControlPill(
                    label = cam.shortLabel,
                    selected = !isQuadView && selectedCam == cam,
                    accentColor = GoldPrimary,
                    onClick = {
                        isQuadView = false
                        autoPatrol = false
                        selectedCam = cam
                        onCamSelected?.invoke(cam)
                    },
                    testTag = "cctv_${cam.name.lowercase()}"
                )
            }
            CctvControlPill(
                label = "4-Cam Quad",
                selected = isQuadView,
                accentColor = EmeraldAccent,
                icon = Icons.Default.GridView,
                onClick = { isQuadView = !isQuadView },
                testTag = "cctv_quad_btn"
            )
            CctvControlPill(
                label = if (isNightVision) "IR Night ON" else "IR Night",
                selected = isNightVision,
                accentColor = Color(0xFF4ADE80),
                icon = Icons.Default.NightlightRound,
                onClick = { isNightVision = !isNightVision },
                testTag = "cctv_night_vision_btn"
            )
        }

        // Bottom Lower-Third Pool & Yield Ticker
        Surface(
            color = Color(0xFF060A14),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${adminConfig.btcPoolDifficultyLabel} • $activePositionsCount Active",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (totalLiveAccruedYieldInr > 0.0) {
                        "+₹${String.format(Locale.US, "%.2f", totalLiveAccruedYieldInr)} (${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(totalLiveAccruedYieldInr, usdtRateInr))} USDT)"
                    } else {
                        "${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}%/Mo"
                    },
                    color = NeonGreen,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun CctvQuadCell(
    cam: CctvCameraChannel,
    liveClockStr: String,
    colorFilter: ColorFilter?,
    panOffset: Float,
    ledBlinkAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .border(0.8.dp, Color.White.copy(alpha = 0.25f))
            .clipToBounds()
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = cam.drawableRes),
            contentDescription = cam.zoneName,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationX = panOffset
                }
        )
        Surface(
            color = Color.Black.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(3.dp)
        ) {
            Text(
                text = "● ${cam.camCode}",
                color = NeonGreen,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 7.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
            )
        }
        Surface(
            color = Color.Black.copy(alpha = 0.75f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
        ) {
            Text(
                text = liveClockStr.takeLast(8),
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(5.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(NeonRed.copy(alpha = ledBlinkAlpha))
        )
    }
}

@Composable
private fun CctvControlPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (selected) accentColor.copy(alpha = 0.22f) else DarkSurface,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, if (selected) accentColor else DarkBorder),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else TextSecondary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = if (selected) accentColor else TextSecondary,
                fontWeight = FontWeight.Black,
                fontSize = 9.5.sp,
                maxLines = 1
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BitcoinLiveStreamWebView(
    url: String,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                @Suppress("DEPRECATION")
                settings.allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                settings.allowUniversalAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                settings.saveFormData = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val target = request?.url?.toString().orEmpty()
                        return !SecurityCryptoHelper.isSafeHttpsUrl(target)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView?, urlString: String?): Boolean {
                        return !SecurityCryptoHelper.isSafeHttpsUrl(urlString.orEmpty())
                    }
                }
                if (SecurityCryptoHelper.isSafeHttpsUrl(url)) {
                    loadUrl(url)
                }
                webViewRef = this
            }
        },
        update = { wv ->
            if (SecurityCryptoHelper.isSafeHttpsUrl(url) && wv.url != url) {
                wv.loadUrl(url)
            }
        },
        modifier = modifier
    )
}
