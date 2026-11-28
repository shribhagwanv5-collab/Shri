package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import kotlin.math.cos
import kotlin.math.sin

data class AppLanguageOption(
    val code: String,
    val displayName: String,
    val subtitle: String
)

@Composable
fun LanguageScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val selectedLanguage by repository.appLanguage.collectAsState()

    val options = remember {
        listOf(
            AppLanguageOption("en", "English", "English (Default)"),
            AppLanguageOption("hi", "हिंदी", "Hindi (भारत)")
        )
    }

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
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Text(
                    text = "Language",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        fontSize = 18.sp
                    ),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            options.forEach { option ->
                val isSelected = selectedLanguage == option.code
                Surface(
                    color = MaterialTheme.colorScheme.surface,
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
                            Toast.makeText(
                                context,
                                if (option.code == "hi") "Language selected: हिंदी" else "Language selected: English",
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (option.code == "en") {
                                UsFlagCircle(modifier = Modifier.size(34.dp))
                            } else {
                                IndiaFlagCircle(modifier = Modifier.size(34.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = option.displayName,
                                    color = if (isSelected) GoldLight else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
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
                            color = if (isSelected) Color(0xFFFF4D4F) else Color.Transparent,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (isSelected) Color(0xFFFF4D4F) else TextSecondary.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.size(26.dp)
                        ) {
                            if (isSelected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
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
