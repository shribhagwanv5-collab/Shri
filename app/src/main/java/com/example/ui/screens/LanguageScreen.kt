package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.AppLocalizer
import com.example.util.LocalAppStrings
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LanguageScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val selectedLanguage by repository.appLanguage.collectAsState()
    val strings = LocalAppStrings.current
    val options = remember { AppLanguage.entries.toList() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header Bar
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .testTag("language_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                        tint = TextPrimary
                    )
                }
                Text(
                    text = strings.languageTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        fontSize = 18.sp
                    ),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    color = GoldPrimary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.selectLanguageHint,
                            color = GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            items(options, key = { it.code }) { option ->
                val isSelected = selectedLanguage == option.code
                Surface(
                    color = if (isSelected) Color(0xFF192231) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) GoldPrimary else DarkBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            repository.setAppLanguage(option.code)
                            val updatedStrings = AppLocalizer.forCode(option.code)
                            Toast.makeText(
                                context,
                                "${updatedStrings.languageSelectedPrefix}: ${option.nativeName}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .testTag("language_option_${option.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(contentAlignment = Alignment.Center) {
                                if (option == AppLanguage.ENGLISH) {
                                    UsFlagCircle(modifier = Modifier.size(38.dp))
                                } else {
                                    IndiaFlagCircle(modifier = Modifier.size(38.dp))
                                }
                                Surface(
                                    color = DarkBackground.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.75.dp, GoldPrimary.copy(alpha = 0.65f)),
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                ) {
                                    Text(
                                        text = option.badgeText,
                                        color = GoldLight,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = option.nativeName,
                                        color = if (isSelected) GoldLight else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = NeonGreen.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = strings.activeBadge,
                                                color = NeonGreen,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = option.subtitle,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Circular Radio Check Indicator
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) NeonGreen else Color.Transparent,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (isSelected) NeonGreen else TextSecondary.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.size(26.dp)
                        ) {
                            if (isSelected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = DarkBackground,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsFlagCircle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clip(CircleShape)) {
        val stripeCount = 9
        val stripeH = size.height / stripeCount
        for (i in 0 until stripeCount) {
            drawRect(
                color = if (i % 2 == 0) Color(0xFFD32F2F) else Color.White,
                topLeft = Offset(0f, i * stripeH),
                size = Size(size.width, stripeH + 1f)
            )
        }
        val cantonW = size.width * 0.52f
        val cantonH = size.height * 0.54f
        drawRect(
            color = Color(0xFF1A237E),
            topLeft = Offset.Zero,
            size = Size(cantonW, cantonH)
        )
        val dotRadius = size.minDimension * 0.032f
        for (row in 0..2) {
            for (col in 0..2) {
                drawCircle(
                    color = Color.White,
                    radius = dotRadius,
                    center = Offset(
                        cantonW * (0.22f + col * 0.28f),
                        cantonH * (0.24f + row * 0.26f)
                    )
                )
            }
        }
    }
}

@Composable
private fun IndiaFlagCircle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clip(CircleShape)) {
        val bandH = size.height / 3f
        drawRect(
            color = Color(0xFFFF9933),
            topLeft = Offset.Zero,
            size = Size(size.width, bandH + 1f)
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(0f, bandH),
            size = Size(size.width, bandH + 1f)
        )
        drawRect(
            color = Color(0xFF138808),
            topLeft = Offset(0f, bandH * 2f),
            size = Size(size.width, bandH + 1f)
        )
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = bandH * 0.36f
        val chakraColor = Color(0xFF000080)
        drawCircle(
            color = chakraColor,
            radius = radius,
            center = center,
            style = Stroke(width = 1.6f)
        )
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            drawLine(
                color = chakraColor,
                start = center,
                end = Offset(
                    center.x + (radius * cos(angle)).toFloat(),
                    center.y + (radius * sin(angle)).toFloat()
                ),
                strokeWidth = 1.1f
            )
        }
    }
}
