package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.LiveCricketMatch
import com.example.ui.theme.*
import com.example.util.SecurityCryptoHelper
import java.net.URLEncoder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class CricketVideoFeedMode { API_ANIMATED_TV, WEB_LIVE_STREAM }

@Composable
fun CricketLiveVideoCard(
    match: LiveCricketMatch?,
    isDeliveryActive: Boolean = false,
    lastDeliveryEventLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var feedMode by remember { mutableStateOf(CricketVideoFeedMode.API_ANIMATED_TV) }
    var streamChannelIndex by remember { mutableIntStateOf(0) }

    val activeTodayMatch = remember(match) {
        if (match != null && (match.isLive || match.isToday)) match else null
    }

    val matchQuery = remember(activeTodayMatch) {
        val raw = if (activeTodayMatch != null) {
            "${activeTodayMatch.teamA} vs ${activeTodayMatch.teamB} live cricket match today"
        } else {
            "live cricket match today"
        }
        URLEncoder.encode(raw, "UTF-8")
    }
    val streamUrls = remember(matchQuery) {
        listOf(
            "YouTube Live" to "https://m.youtube.com/results?search_query=$matchQuery",
            "ESPNcricinfo" to "https://www.espncricinfo.com/live-cricket-score",
            "ICC.tv" to "https://www.icc-cricket.com/videos"
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF070D17)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cricket_live_video_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Broadcast Header + Feed Mode Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C1524))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = "Live Cricket Broadcast",
                        tint = NeonRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (activeTodayMatch != null) "LIVE TODAY: ${activeTodayMatch.teamA} vs ${activeTodayMatch.teamB}" else "TODAY'S LIVE CRICKET TV",
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (feedMode == CricketVideoFeedMode.API_ANIMATED_TV) NeonRed else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { feedMode = CricketVideoFeedMode.API_ANIMATED_TV }
                            .testTag("cricket_mode_api_tv")
                    ) {
                        Text(
                            text = "API Live TV",
                            color = if (feedMode == CricketVideoFeedMode.API_ANIMATED_TV) Color.White else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = if (feedMode == CricketVideoFeedMode.WEB_LIVE_STREAM) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { feedMode = CricketVideoFeedMode.WEB_LIVE_STREAM }
                            .testTag("cricket_mode_web_stream")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = "Watch Live Video Stream",
                                tint = if (feedMode == CricketVideoFeedMode.WEB_LIVE_STREAM) DarkBackground else GoldLight,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Live Video",
                                color = if (feedMode == CricketVideoFeedMode.WEB_LIVE_STREAM) DarkBackground else GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            if (feedMode == CricketVideoFeedMode.API_ANIMATED_TV) {
                ApiAnimatedStadiumBroadcastView(
                    match = activeTodayMatch,
                    isDeliveryActive = isDeliveryActive,
                    lastDeliveryEventLabel = lastDeliveryEventLabel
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            streamUrls.forEachIndexed { idx, (label, _) ->
                                val isSel = streamChannelIndex == idx
                                Surface(
                                    color = if (isSel) GoldPrimary.copy(alpha = 0.22f) else DarkSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (isSel) GoldPrimary else DarkBorder),
                                    modifier = Modifier.clickable { streamChannelIndex = idx }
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
                                val targetUrl = streamUrls[streamChannelIndex].second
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

                    CricketLiveStreamWebView(
                        url = streamUrls[streamChannelIndex].second,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ApiAnimatedStadiumBroadcastView(
    match: LiveCricketMatch?,
    isDeliveryActive: Boolean,
    lastDeliveryEventLabel: String?
) {
    val infiniteTransition = rememberInfiniteTransition(label = "cricketBroadcastLoop")
    val cycleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isDeliveryActive) 1500 else 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "deliveryPhase"
    )
    val liveDotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDot"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9.2f)
            .background(Color(0xFF04140B))
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val skyBrush = Brush.verticalGradient(
                        listOf(Color(0xFF071124), Color(0xFF0B2918), Color(0xFF072110))
                    )
                    val leftLightCenter = Offset(w * 0.14f, h * 0.08f)
                    val rightLightCenter = Offset(w * 0.86f, h * 0.08f)
                    val lightRadius = (w * 0.32f).coerceAtLeast(1f)
                    val leftLightBrush = Brush.radialGradient(
                        listOf(Color(0xFFE0F7FA).copy(alpha = 0.22f), Color.Transparent),
                        center = leftLightCenter,
                        radius = lightRadius
                    )
                    val rightLightBrush = Brush.radialGradient(
                        listOf(Color(0xFFE0F7FA).copy(alpha = 0.22f), Color.Transparent),
                        center = rightLightCenter,
                        radius = lightRadius
                    )
                    val ovalTop = h * 0.18f
                    val ovalH = h * 0.72f
                    val groundBrush = Brush.radialGradient(
                        listOf(Color(0xFF157A3B), Color(0xFF0B4F24)),
                        center = Offset(w / 2f, ovalTop + ovalH / 2f),
                        radius = (w * 0.55f).coerceAtLeast(1f)
                    )
                    val pitchW = w * 0.14f
                    val pitchH = ovalH * 0.52f
                    val pitchX = (w - pitchW) / 2f
                    val pitchY = ovalTop + (ovalH - pitchH) / 2f
                    val pitchCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    val trailPath = Path()
                    val boundaryTopLeft = Offset(w * 0.08f, ovalTop + 4.dp.toPx())
                    val boundarySize = Size(w * 0.84f, ovalH - 8.dp.toPx())
                    val boundaryStroke = Stroke(width = 1.6.dp.toPx())
                    val innerTopLeft = Offset(w * 0.22f, ovalTop + ovalH * 0.16f)
                    val innerSize = Size(w * 0.56f, ovalH * 0.68f)
                    val innerStroke = Stroke(width = 1.dp.toPx())
                    val stumpColor = Color(0xFFFFF8E1)
                    val stumpStrokeW = 1.6.dp.toPx()
                    val trailStroke = Stroke(width = 2.dp.toPx())
                    val ballOutlineStroke = Stroke(width = 0.9.dp.toPx())

                    onDrawBehind {
                        // Night stadium sky + floodlights
                        drawRect(brush = skyBrush)
                        // Left & right stadium floodlight glow cones
                        drawCircle(brush = leftLightBrush, radius = lightRadius, center = leftLightCenter)
                        drawCircle(brush = rightLightBrush, radius = lightRadius, center = rightLightCenter)

                        // Green Cricket Ground Oval
                        drawOval(
                            brush = groundBrush,
                            topLeft = Offset(w * 0.06f, ovalTop),
                            size = Size(w * 0.88f, ovalH)
                        )
                        // Boundary rope
                        drawOval(
                            color = Color.White.copy(alpha = 0.72f),
                            topLeft = boundaryTopLeft,
                            size = boundarySize,
                            style = boundaryStroke
                        )
                        // 30-yard inner circle
                        drawOval(
                            color = Color.White.copy(alpha = 0.28f),
                            topLeft = innerTopLeft,
                            size = innerSize,
                            style = innerStroke
                        )

                        // Center 22-yard pitch strip
                        drawRoundRect(
                            color = Color(0xFFD7B679),
                            topLeft = Offset(pitchX, pitchY),
                            size = Size(pitchW, pitchH),
                            cornerRadius = pitchCorner
                        )

                        // Stumps top & bottom
                        for (s in -1..1) {
                            val sx = w / 2f + s * 3.5.dp.toPx()
                            drawLine(stumpColor, Offset(sx, pitchY + 6.dp.toPx()), Offset(sx, pitchY + 14.dp.toPx()), strokeWidth = stumpStrokeW)
                            drawLine(stumpColor, Offset(sx, pitchY + pitchH - 14.dp.toPx()), Offset(sx, pitchY + pitchH - 6.dp.toPx()), strokeWidth = stumpStrokeW)
                        }

                        // Animated Bowler, Crimson Ball Delivery & Shot Arc
                        val phase = cycleProgress
                        val pitchFraction = if (phase < 0.55f) phase / 0.55f else 1f
                        val ballStart = Offset(w / 2f, pitchY + 14.dp.toPx())
                        val ballBounce = Offset(w / 2f + 2.dp.toPx(), pitchY + pitchH * 0.72f)
                        val ballHitEnd = Offset(w * 0.82f, ovalTop + ovalH * 0.22f)

                        val ballPos = if (phase < 0.55f) {
                            val t = pitchFraction
                            val bx = ballStart.x + (ballBounce.x - ballStart.x) * t
                            val by = ballStart.y + (ballBounce.y - ballStart.y) * t
                            Offset(bx, by)
                        } else {
                            val t = ((phase - 0.55f) / 0.45f).coerceIn(0f, 1f)
                            val arcLift = sin(t * PI).toFloat() * 38.dp.toPx()
                            Offset(
                                x = ballBounce.x + (ballHitEnd.x - ballBounce.x) * t,
                                y = ballBounce.y + (ballHitEnd.y - ballBounce.y) * t - arcLift
                            )
                        }

                        // Bowler marker
                        drawCircle(
                            color = Color(0xFF2979FF),
                            radius = 5.dp.toPx(),
                            center = Offset(w / 2f - 8.dp.toPx(), pitchY + 10.dp.toPx())
                        )
                        // Batsman marker + swing
                        drawCircle(
                            color = GoldPrimary,
                            radius = 5.5.dp.toPx(),
                            center = Offset(w / 2f + 6.dp.toPx(), pitchY + pitchH - 10.dp.toPx())
                        )
                        val batAngle = if (phase in 0.50f..0.72f) 0.9f else 0.25f
                        drawLine(
                            color = Color(0xFFFFECB3),
                            start = Offset(w / 2f + 6.dp.toPx(), pitchY + pitchH - 10.dp.toPx()),
                            end = Offset(
                                w / 2f + 6.dp.toPx() + cos(batAngle) * 14.dp.toPx(),
                                pitchY + pitchH - 10.dp.toPx() - sin(batAngle) * 14.dp.toPx()
                            ),
                            strokeWidth = 2.6.dp.toPx()
                        )

                        // Shot path trail
                        if (phase >= 0.55f) {
                            trailPath.reset()
                            trailPath.moveTo(ballBounce.x, ballBounce.y)
                            trailPath.quadraticBezierTo(w * 0.68f, ovalTop + ovalH * 0.24f, ballPos.x, ballPos.y)
                            drawPath(
                                path = trailPath,
                                color = GoldLight.copy(alpha = 0.65f),
                                style = trailStroke
                            )
                        }

                        // Flying Red Leather Cricket Ball
                        drawCircle(
                            color = Color(0xFFD50000),
                            radius = 4.5.dp.toPx(),
                            center = ballPos
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.7f),
                            radius = 4.5.dp.toPx(),
                            center = ballPos,
                            style = ballOutlineStroke
                        )
                    }
                }
        )

        // Broadcast Top-Left LIVE HD Bug
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = NeonRed.copy(alpha = liveDotAlpha),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "● LIVE API TV",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            if (!lastDeliveryEventLabel.isNullOrBlank()) {
                Surface(
                    color = GoldPrimary,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = lastDeliveryEventLabel,
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Broadcast Bottom Lower-Third Live Score Overlay (Synced with ESPN API!)
        Surface(
            color = Color(0xFF060A14).copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.SportsCricket, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (match != null) "${match.teamA} ${match.scoreA}  •  ${match.teamB} ${match.scoreB}" else "Today's Live Match Feed (No Past Match)",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = match?.statusLabel ?: "TODAY",
                    color = NeonGreen,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CricketLiveStreamWebView(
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
