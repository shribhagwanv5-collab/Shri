package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.ui.theme.*
import com.example.util.ImageUtils

/**
 * Luxury Monte Carlo styled promo banner that auto-adjusts cleanly for uploaded gallery/URL
 * posters while rendering custom default banners in an obsidian & 24K champagne gold showcase frame.
 */
@Composable
fun AdaptivePromoBannerCard(
    badge: String,
    badgeColor: Color,
    title: String,
    subtitle: String,
    actionText: String,
    gradient: List<Color>,
    icon: ImageVector,
    customImageUrl: String,
    useDefaultArtwork: Boolean,
    pageNumber: Int,
    totalPages: Int,
    onClick: () -> Unit,
    cornerRadius: Dp = 22.dp,
    minHeight: Dp = 148.dp,
    maxHeight: Dp = 248.dp,
    testTagName: String = "adaptive_banner_card",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coilModel = remember(customImageUrl) { ImageUtils.toCoilModel(customImageUrl) }
    val hasCustomImage = coilModel != null

    val initialAspectRatio = remember(coilModel) {
        when (coilModel) {
            is ByteArray -> {
                try {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(coilModel, 0, coilModel.size, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(1.38f, 2.75f)
                    } else {
                        2.05f
                    }
                } catch (_: Exception) {
                    2.05f
                }
            }
            else -> 2.05f
        }
    }

    var detectedAspectRatio by remember(coilModel) { mutableFloatStateOf(initialAspectRatio) }

    val cardShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val jewelFirst = gradient.firstOrNull() ?: Color(0xFF2B1E08)
    val jewelLast = gradient.lastOrNull() ?: ChampagneGold

    val luxuryBackdropBrush = remember(jewelFirst, jewelLast) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF06080F),
                jewelFirst.copy(alpha = 0.92f),
                jewelLast.copy(alpha = 0.58f),
                Color(0xFF080B14)
            )
        )
    }

    val heroOverlayBrush = remember(jewelFirst) {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF3E040C).copy(alpha = 0.90f),
                Color(0xFF6A0816).copy(alpha = 0.56f),
                Color.Transparent
            )
        )
    }

    val bottomScrimBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF05070D).copy(alpha = 0.86f)
            )
        )
    }

    val customImageRequest = remember(coilModel, context) {
        coilModel?.let { model ->
            ImageRequest.Builder(context)
                .data(model)
                .size(960, 540)
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.RGB_565)
                .memoryCacheKey("banner_custom_${customImageUrl.hashCode()}")
                .crossfade(false)
                .build()
        }
    }

    val defaultArtworkRequest = remember(useDefaultArtwork, hasCustomImage, context) {
        if (!hasCustomImage && useDefaultArtwork) {
            ImageRequest.Builder(context)
                .data(R.drawable.img_banner_member_deposit)
                .size(960, 480)
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.RGB_565)
                .memoryCacheKey("banner_hero_member_deposit")
                .crossfade(false)
                .build()
        } else null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF06080F)),
        shape = cardShape,
        border = BorderStroke(1.35.dp, LuxuryBrushes.goldBezelHorizontal),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight, max = maxHeight)
            .aspectRatio(detectedAspectRatio, matchHeightConstraintsFirst = false)
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(luxuryBackdropBrush)
                .drawBehind {
                    val w = size.width
                    val h = size.height

                    // Ambient jewel radial spotlight (top-right)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                jewelLast.copy(alpha = 0.34f),
                                GoldPrimary.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.84f, h * 0.28f),
                            radius = w * 0.56f
                        ),
                        radius = w * 0.56f,
                        center = Offset(w * 0.84f, h * 0.28f)
                    )

                    // Art-deco luxury champagne diagonal filigree hairlines
                    if (!hasCustomImage) {
                        val step = 34.dp.toPx()
                        var x = -h
                        while (x < w + h) {
                            drawLine(
                                color = ChampagneGold.copy(alpha = 0.065f),
                                start = Offset(x, h),
                                end = Offset(x + h * 0.85f, 0f),
                                strokeWidth = 0.8.dp.toPx()
                            )
                            x += step
                        }
                    }

                    // Recessed watchmaker-style champagne gold inner hairline bezel
                    val inset = 5.5.dp.toPx()
                    val innerCorner = (cornerRadius - 5.dp).coerceAtLeast(10.dp).toPx()
                    drawRoundRect(
                        color = GoldCream.copy(alpha = 0.24f),
                        topLeft = Offset(inset, inset),
                        size = Size(w - inset * 2f, h - inset * 2f),
                        cornerRadius = CornerRadius(innerCorner, innerCorner),
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                }
        ) {
            if (customImageRequest != null) {
                AsyncImage(
                    model = customImageRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val s = state.painter.intrinsicSize
                        if (s.width > 0f && s.height > 0f) {
                            val ratio = (s.width / s.height).coerceIn(1.38f, 2.75f)
                            if (kotlin.math.abs(ratio - detectedAspectRatio) > 0.04f) {
                                detectedAspectRatio = ratio
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .align(Alignment.BottomCenter)
                        .background(bottomScrimBrush)
                )
            } else if (defaultArtworkRequest != null) {
                AsyncImage(
                    model = defaultArtworkRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(heroOverlayBrush)
                )
            }

            if (!hasCustomImage) {
                // Luxury framed emblem glow on right
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .align(Alignment.CenterEnd)
                        .offset(x = 18.dp, y = 4.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    GoldPrimary.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = GoldCream.copy(alpha = 0.15f),
                        modifier = Modifier.size(72.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Royal Badge + Counter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF0A0D16).copy(alpha = 0.86f),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(0.85.dp, badgeColor.copy(alpha = 0.8f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = badge,
                                color = GoldCream,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF070A12).copy(alpha = 0.78f),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(0.75.dp, ChampagneGold.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${pageNumber.toString().padStart(2, '0')} / ${totalPages.toString().padStart(2, '0')}",
                            color = GoldLight,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                // Editorial Serif Centerpiece Headline
                if (!hasCustomImage) {
                    Column(modifier = Modifier.padding(end = 44.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFontFamily,
                                fontWeight = FontWeight.Black,
                                color = GoldCream,
                                letterSpacing = 0.4.sp,
                                fontSize = 18.sp,
                                lineHeight = 22.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFFD6DEEB),
                                    fontSize = 11.sp,
                                    lineHeight = 14.5.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Bottom Row: Live VIP Status + 24K Gold CTA Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasCustomImage) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlayfairDisplayFontFamily,
                                color = GoldCream,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                    } else {
                        Surface(
                            color = EmeraldAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(0.65.dp, EmeraldAccent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "VIP LOUNGE LIVE",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(LuxuryBrushes.goldButtonGradient)
                            .padding(horizontal = 12.dp, vertical = 5.5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = actionText,
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                letterSpacing = 0.4.sp,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = DarkBackground,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
