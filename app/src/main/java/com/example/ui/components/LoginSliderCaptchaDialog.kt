package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class CaptchaStatus {
    IDLE,
    DRAGGING,
    VERIFIED,
    FAILED
}

/**
 * Security Slider Jigsaw Captcha Dialog shown during Login verification.
 * Renders a golden-hour alpine lake landscape onto a cached ImageBitmap and
 * aligns a movable jigsaw cutout piece 1:1 with the horizontal "Hold and slide" track.
 */
@Composable
fun LoginSliderCaptchaDialog(
    onVerified: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var refreshNonce by remember { mutableIntStateOf(0) }
    var targetFraction by remember(refreshNonce) {
        mutableFloatStateOf(Random.nextFloat() * 0.42f + 0.36f) // 0.36 .. 0.78 along movable span
    }
    var slotYFraction by remember(refreshNonce) {
        mutableFloatStateOf(Random.nextFloat() * 0.24f + 0.30f) // 0.30 .. 0.54 vertically
    }
    var status by remember(refreshNonce) { mutableStateOf(CaptchaStatus.IDLE) }

    val dragFraction = remember { Animatable(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    val sceneBitmap: ImageBitmap = remember(refreshNonce) {
        createMountainLakeSceneBitmap(width = 680, height = 380, seed = refreshNonce)
    }

    val pieceSizeDp = 56.dp
    val thumbWidthDp = 52.dp
    val pieceSizePx = with(density) { pieceSizeDp.toPx() }
    val thumbWidthPx = with(density) { thumbWidthDp.toPx() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.5.dp, ChampagneGold.copy(alpha = 0.75f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_captcha_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Header Row: Title + Refresh + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Security Verification",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (status != CaptchaStatus.VERIFIED) {
                                    scope.launch {
                                        dragFraction.snapTo(0f)
                                        refreshNonce++
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("captcha_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Puzzle",
                                tint = GoldLight,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("captcha_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Captcha",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Jigsaw Scenic Puzzle Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val totalPieceSpanX = (w - pieceSizePx * 1.25f).coerceAtLeast(1f)
                        val targetX = pieceSizePx * 0.12f + targetFraction * totalPieceSpanX
                        val currentX = pieceSizePx * 0.12f + dragFraction.value.coerceIn(0f, 1f) * totalPieceSpanX
                        val slotY = (h - pieceSizePx * 1.25f).coerceAtLeast(1f) * slotYFraction

                        // 1. Draw cached scenic backdrop
                        drawImage(
                            image = sceneBitmap,
                            dstSize = IntSize(w.roundToInt(), h.roundToInt())
                        )

                        // Reusable classic jigsaw silhouette centered in [0..pieceSizePx] box
                        val jigsawPath = buildJigsawPath(pieceSizePx)

                        // 2. Darkened cutout slot at target position
                        translate(left = targetX, top = slotY) {
                            drawPath(
                                path = jigsawPath,
                                color = Color(0xAA0B101B)
                            )
                            drawPath(
                                path = jigsawPath,
                                color = Color.White.copy(alpha = 0.85f),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }

                        // 3. Movable jigsaw piece clipped to exact slice from (targetX, slotY)
                        translate(left = currentX, top = slotY) {
                            // Soft outer shadow
                            translate(left = 2.dp.toPx(), top = 2.dp.toPx()) {
                                drawPath(
                                    path = jigsawPath,
                                    color = Color.Black.copy(alpha = 0.45f)
                                )
                            }

                            clipPath(path = jigsawPath) {
                                drawImage(
                                    image = sceneBitmap,
                                    dstOffset = IntOffset(-targetX.roundToInt(), -slotY.roundToInt()),
                                    dstSize = IntSize(w.roundToInt(), h.roundToInt())
                                )
                            }

                            val outlineColor = when (status) {
                                CaptchaStatus.VERIFIED -> NeonGreen
                                CaptchaStatus.FAILED -> NeonRed
                                else -> Color.White
                            }
                            drawPath(
                                path = jigsawPath,
                                color = outlineColor,
                                style = Stroke(width = 2.2.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Slider Track ("Hold and slide") matching reference screenshot
                val trackBgColor = when (status) {
                    CaptchaStatus.VERIFIED -> Color(0xFF0A2E1F)
                    CaptchaStatus.FAILED -> Color(0xFF331019)
                    else -> Color(0xFFF3F4F6)
                }
                val progressColor = when (status) {
                    CaptchaStatus.VERIFIED -> EmeraldAccent.copy(alpha = 0.35f)
                    CaptchaStatus.FAILED -> NeonRed.copy(alpha = 0.30f)
                    else -> GoldPrimary.copy(alpha = 0.35f)
                }
                val promptText = when (status) {
                    CaptchaStatus.VERIFIED -> "Verified! Logging in..."
                    CaptchaStatus.FAILED -> "Mismatch — try again"
                    else -> "Hold and slide"
                }
                val promptTextColor = when (status) {
                    CaptchaStatus.VERIFIED -> NeonGreen
                    CaptchaStatus.FAILED -> Color(0xFFFF8A9E)
                    else -> Color(0xFF475569)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(trackBgColor)
                        .border(
                            width = 1.dp,
                            color = when (status) {
                                CaptchaStatus.VERIFIED -> EmeraldAccent
                                CaptchaStatus.FAILED -> NeonRed
                                else -> Color(0xFFD1D5DB)
                            },
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onSizeChanged { trackWidthPx = it.width.toFloat() }
                ) {
                    val usableTrackPx = (trackWidthPx - thumbWidthPx).coerceAtLeast(1f)
                    val thumbOffsetPx = (dragFraction.value.coerceIn(0f, 1f) * usableTrackPx).roundToInt()

                    // Active fill behind dragged thumb
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(with(density) { (thumbOffsetPx + thumbWidthPx * 0.5f).toDp() })
                            .background(progressColor)
                    )

                    // Center label
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = promptText,
                            color = promptTextColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Draggable Slider Thumb (>>)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset { IntOffset(thumbOffsetPx, 0) }
                            .width(thumbWidthDp)
                            .fillMaxHeight()
                            .padding(2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (status) {
                                    CaptchaStatus.VERIFIED -> EmeraldAccent
                                    CaptchaStatus.FAILED -> NeonRed
                                    else -> Color.White
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (status == CaptchaStatus.IDLE || status == CaptchaStatus.DRAGGING) {
                                    Color(0xFFCBD5E1)
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(6.dp)
                            )
                            .pointerInput(refreshNonce, usableTrackPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        if (status != CaptchaStatus.VERIFIED) {
                                            status = CaptchaStatus.DRAGGING
                                        }
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        if (status == CaptchaStatus.VERIFIED) return@detectHorizontalDragGestures
                                        val nextFrac = (dragFraction.value + dragAmount / usableTrackPx).coerceIn(0f, 1f)
                                        scope.launch {
                                            dragFraction.snapTo(nextFrac)
                                        }
                                    },
                                    onDragEnd = {
                                        if (status == CaptchaStatus.VERIFIED) return@detectHorizontalDragGestures
                                        val diff = abs(dragFraction.value - targetFraction)
                                        // Allow realistic finger tolerance (~5% of track span)
                                        if (diff <= 0.055f) {
                                            status = CaptchaStatus.VERIFIED
                                            scope.launch {
                                                dragFraction.animateTo(targetFraction, tween(140))
                                                delay(350L)
                                                onVerified()
                                            }
                                        } else {
                                            status = CaptchaStatus.FAILED
                                            scope.launch {
                                                dragFraction.animateTo(0f, tween(280))
                                                delay(420L)
                                                refreshNonce++
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        if (status != CaptchaStatus.VERIFIED) {
                                            status = CaptchaStatus.IDLE
                                            scope.launch { dragFraction.animateTo(0f, tween(220)) }
                                        }
                                    }
                                )
                            }
                            .testTag("captcha_slider_thumb")
                    ) {
                        Icon(
                            imageVector = when (status) {
                                CaptchaStatus.VERIFIED -> Icons.Default.Check
                                CaptchaStatus.FAILED -> Icons.Default.Close
                                else -> Icons.Default.KeyboardDoubleArrowRight
                            },
                            contentDescription = "Slide to verify",
                            tint = if (status == CaptchaStatus.VERIFIED || status == CaptchaStatus.FAILED) {
                                Color.White
                            } else {
                                Color(0xFF0F172A)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Builds a classic jigsaw piece path within [0..s] x [0..s] with an upward head tab
 * and inward right socket, matching standard puzzle verification silhouettes.
 */
private fun buildJigsawPath(s: Float): Path {
    val tabR = s * 0.16f
    return Path().apply {
        moveTo(0f, 0f)
        // Top edge with protruding rounded tab
        lineTo(s * 0.34f, 0f)
        cubicTo(s * 0.30f, -tabR * 1.15f, s * 0.70f, -tabR * 1.15f, s * 0.66f, 0f)
        lineTo(s, 0f)

        // Right edge with protruding rounded tab
        lineTo(s, s * 0.34f)
        cubicTo(s + tabR * 1.15f, s * 0.30f, s + tabR * 1.15f, s * 0.70f, s, s * 0.66f)
        lineTo(s, s)

        // Bottom edge
        lineTo(0f, s)

        // Left edge with inward notch
        lineTo(0f, s * 0.66f)
        cubicTo(tabR * 0.95f, s * 0.70f, tabR * 0.95f, s * 0.30f, 0f, s * 0.34f)
        close()
    }
}

/**
 * Procedurally renders a crisp alpine sunset lake panorama bitmap once per puzzle nonce
 * so both the scenic backdrop and the clipped jigsaw slice share identical pixel imagery.
 */
private fun createMountainLakeSceneBitmap(width: Int, height: Int, seed: Int): ImageBitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val horizonY = height * 0.56f
    val sunX = width * (0.62f + ((seed % 3) - 1) * 0.08f)

    // Sunset sky gradient
    paint.shader = LinearGradient(
        0f, 0f, 0f, horizonY,
        intArrayOf(
            android.graphics.Color.rgb(22, 46, 77),
            android.graphics.Color.rgb(86, 121, 161),
            android.graphics.Color.rgb(245, 198, 120),
            android.graphics.Color.rgb(253, 224, 164)
        ),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, width.toFloat(), horizonY, paint)

    // Lake water reflection gradient
    paint.shader = LinearGradient(
        0f, horizonY, 0f, height.toFloat(),
        intArrayOf(
            android.graphics.Color.rgb(252, 217, 152),
            android.graphics.Color.rgb(184, 178, 168),
            android.graphics.Color.rgb(42, 68, 99),
            android.graphics.Color.rgb(14, 24, 41)
        ),
        floatArrayOf(0f, 0.25f, 0.68f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, horizonY, width.toFloat(), height.toFloat(), paint)
    paint.shader = null

    // Soft sun glow
    paint.color = android.graphics.Color.argb(120, 255, 240, 190)
    canvas.drawCircle(sunX, horizonY * 0.72f, height * 0.22f, paint)

    // Distant sunlit mountain range
    val backMtn = android.graphics.Path().apply {
        moveTo(0f, horizonY)
        lineTo(width * 0.14f, height * 0.26f)
        lineTo(width * 0.30f, height * 0.38f)
        lineTo(width * 0.47f, height * 0.20f)
        lineTo(width * 0.64f, height * 0.40f)
        lineTo(width * 0.82f, height * 0.28f)
        lineTo(width.toFloat(), height * 0.36f)
        lineTo(width.toFloat(), horizonY)
        close()
    }
    paint.color = android.graphics.Color.rgb(52, 74, 102)
    canvas.drawPath(backMtn, paint)

    // Left foreground dark alpine ridge
    val leftMtn = android.graphics.Path().apply {
        moveTo(0f, height * 0.12f)
        lineTo(width * 0.18f, height * 0.24f)
        lineTo(width * 0.38f, horizonY)
        lineTo(0f, horizonY)
        close()
    }
    paint.color = android.graphics.Color.rgb(20, 32, 52)
    canvas.drawPath(leftMtn, paint)

    // Reflected mountain shadows in calm lake
    val reflectLeft = android.graphics.Path().apply {
        moveTo(0f, horizonY)
        lineTo(width * 0.38f, horizonY)
        lineTo(width * 0.18f, height * 0.88f)
        lineTo(0f, height * 0.96f)
        close()
    }
    paint.color = android.graphics.Color.argb(135, 18, 30, 50)
    canvas.drawPath(reflectLeft, paint)

    // Subtle water shimmer ripples
    paint.color = android.graphics.Color.argb(70, 255, 236, 179)
    paint.strokeWidth = 2f
    for (i in 1..10) {
        val ry = horizonY + i * (height * 0.036f)
        val rw = width * (0.45f - i * 0.03f)
        canvas.drawLine(sunX - rw * 0.5f, ry, sunX + rw * 0.5f, ry, paint)
    }

    // Foreground lake rocks matching reference composition
    paint.color = android.graphics.Color.rgb(15, 20, 30)
    val rock1 = android.graphics.Path().apply {
        moveTo(width * 0.26f, height * 0.92f)
        lineTo(width * 0.33f, height * 0.80f)
        lineTo(width * 0.42f, height * 0.89f)
        lineTo(width * 0.35f, height * 0.95f)
        close()
    }
    val rock2 = android.graphics.Path().apply {
        moveTo(width * 0.54f, height * 0.94f)
        lineTo(width * 0.65f, height * 0.81f)
        lineTo(width * 0.78f, height * 0.90f)
        lineTo(width * 0.67f, height * 0.97f)
        close()
    }
    canvas.drawPath(rock1, paint)
    canvas.drawPath(rock2, paint)

    return bmp.asImageBitmap()
}
