package com.example.ui.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.model.AviatorProvider
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.NeonRed

internal fun providerArenaGradientColors(provider: AviatorProvider): List<Color> = when (provider) {
    AviatorProvider.SPRIBE -> listOf(Color(0xFF23070D), Color(0xFF0A0C14), Color(0xFF05070B))
    AviatorProvider.TURBO_JETX -> listOf(Color(0xFF261704), Color(0xFF100E18), Color(0xFF06070C))
    AviatorProvider.PRAGMATIC_SPACEMAN -> listOf(Color(0xFF1A0938), Color(0xFF0C0920), Color(0xFF05060E))
    AviatorProvider.SMARTSOFT_BALLOON -> listOf(Color(0xFF04253B), Color(0xFF081426), Color(0xFF050810))
    AviatorProvider.BET_CRASH -> listOf(Color(0xFF04281B), Color(0xFF081414), Color(0xFF05080B))
    AviatorProvider.EAGLE_CRASH -> listOf(Color(0xFF2B1304), Color(0xFF140B0D), Color(0xFF06070B))
}

internal fun providerVehicleTitle(provider: AviatorProvider): String = when (provider) {
    AviatorProvider.SPRIBE -> "SPRIBE • RED AVIATOR"
    AviatorProvider.TURBO_JETX -> "TURBO • SUPERSONIC JETX"
    AviatorProvider.PRAGMATIC_SPACEMAN -> "PRAGMATIC • SPACEMAN"
    AviatorProvider.SMARTSOFT_BALLOON -> "SMARTSOFT • BALLOON X"
    AviatorProvider.BET_CRASH -> "1xBET • ROCKET CRASH"
    AviatorProvider.EAGLE_CRASH -> "SKYKING • EAGLE AVIATOR"
}

internal fun providerCrashedBannerText(provider: AviatorProvider): String = when (provider) {
    AviatorProvider.SPRIBE -> "FLEW AWAY!"
    AviatorProvider.TURBO_JETX -> "JET BURNOUT!"
    AviatorProvider.PRAGMATIC_SPACEMAN -> "LOST IN ORBIT!"
    AviatorProvider.SMARTSOFT_BALLOON -> "BALLOON POPPED!"
    AviatorProvider.BET_CRASH -> "ROCKET CRASHED!"
    AviatorProvider.EAGLE_CRASH -> "EAGLE FLEW AWAY!"
}

internal fun providerHistoryLabel(provider: AviatorProvider): String = when (provider) {
    AviatorProvider.SPRIBE -> "SPRIBE RESULTS"
    AviatorProvider.TURBO_JETX -> "JETX RESULTS"
    AviatorProvider.PRAGMATIC_SPACEMAN -> "SPACEMAN RESULTS"
    AviatorProvider.SMARTSOFT_BALLOON -> "BALLOON X RESULTS"
    AviatorProvider.BET_CRASH -> "BETCRASH RESULTS"
    AviatorProvider.EAGLE_CRASH -> "EAGLE RESULTS"
}

internal fun DrawScope.drawProviderArenaBackdrop(
    provider: AviatorProvider,
    themeColor: Color,
    accentColor: Color,
    pulsePhase: Float
) {
    val w = size.width
    val h = size.height

    when (provider) {
        AviatorProvider.SPRIBE -> {
            // Classic Red Aviator concentric radar rings + sweeping radial crosshairs
            for (r in 1..4) {
                drawCircle(
                    color = themeColor.copy(alpha = 0.14f - r * 0.02f),
                    radius = h * (0.24f * r),
                    center = Offset(w * 0.08f, h * 0.92f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            for (i in 1..4) {
                val y = h * (i / 5f)
                drawLine(
                    color = ChampagneGold.copy(alpha = 0.07f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }

        AviatorProvider.TURBO_JETX -> {
            // Supersonic horizon + high-speed diagonal Mach shock lines
            for (i in 0..6) {
                val startX = w * (0.12f * i) + (pulsePhase * 4f)
                drawLine(
                    color = accentColor.copy(alpha = 0.11f),
                    start = Offset(startX, h),
                    end = Offset(startX + w * 0.35f, 0f),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(themeColor.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(w * 0.84f, h * 0.24f),
                    radius = h * 0.55f
                ),
                radius = h * 0.55f,
                center = Offset(w * 0.84f, h * 0.24f)
            )
        }

        AviatorProvider.PRAGMATIC_SPACEMAN -> {
            // Cosmic nebula + Saturn ringed planet + starfield
            val planetCenter = Offset(w * 0.82f, h * 0.24f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.35f), themeColor.copy(alpha = 0.12f), Color.Transparent),
                    center = planetCenter,
                    radius = 44.dp.toPx()
                ),
                radius = 44.dp.toPx(),
                center = planetCenter
            )
            drawCircle(
                color = themeColor.copy(alpha = 0.45f),
                radius = 18.dp.toPx(),
                center = planetCenter
            )
            rotate(degrees = -18f, pivot = planetCenter) {
                drawOval(
                    color = accentColor.copy(alpha = 0.5f),
                    topLeft = Offset(planetCenter.x - 30.dp.toPx(), planetCenter.y - 6.dp.toPx()),
                    size = Size(60.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
            val stars = listOf(
                0.12f to 0.18f, 0.28f to 0.12f, 0.44f to 0.22f,
                0.62f to 0.14f, 0.18f to 0.42f, 0.52f to 0.38f, 0.72f to 0.52f
            )
            stars.forEachIndexed { idx, (sx, sy) ->
                val radius = if (idx % 2 == 0) 2.dp.toPx() else 1.4.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f),
                    radius = radius,
                    center = Offset(w * sx, h * sy)
                )
            }
        }

        AviatorProvider.SMARTSOFT_BALLOON -> {
            // Atmospheric clouds & altitude markers
            for (i in 1..3) {
                val y = h * (i / 4f)
                drawLine(
                    color = accentColor.copy(alpha = 0.10f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 0.9.dp.toPx()
                )
            }
            val cloudSpots = listOf(
                Offset(w * 0.22f, h * 0.26f),
                Offset(w * 0.75f, h * 0.20f),
                Offset(w * 0.58f, h * 0.62f)
            )
            cloudSpots.forEach { c ->
                drawCircle(color = Color.White.copy(alpha = 0.08f), radius = 16.dp.toPx(), center = c)
                drawCircle(color = Color.White.copy(alpha = 0.08f), radius = 12.dp.toPx(), center = Offset(c.x + 14.dp.toPx(), c.y + 3.dp.toPx()))
                drawCircle(color = Color.White.copy(alpha = 0.08f), radius = 11.dp.toPx(), center = Offset(c.x - 13.dp.toPx(), c.y + 4.dp.toPx()))
            }
        }

        AviatorProvider.BET_CRASH -> {
            // Neon Emerald Cyber telemetry grid + diagonal vector rails
            for (i in 1..5) {
                val y = h * (i / 6f)
                drawLine(
                    color = themeColor.copy(alpha = 0.09f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
            for (i in 1..6) {
                val x = w * (i / 7f)
                drawLine(
                    color = accentColor.copy(alpha = 0.06f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }

        AviatorProvider.EAGLE_CRASH -> {
            // Golden Sunburst Canyon silhouette + soaring altitude lines
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.24f), themeColor.copy(alpha = 0.09f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.25f),
                    radius = h * 0.55f
                ),
                radius = h * 0.55f,
                center = Offset(w * 0.78f, h * 0.25f)
            )
            val peaks = Path().apply {
                moveTo(0f, h)
                lineTo(w * 0.16f, h * 0.72f)
                lineTo(w * 0.34f, h * 0.84f)
                lineTo(w * 0.56f, h * 0.62f)
                lineTo(w * 0.78f, h * 0.80f)
                lineTo(w * 0.94f, h * 0.68f)
                lineTo(w, h * 0.76f)
                lineTo(w, h)
                close()
            }
            drawPath(path = peaks, color = themeColor.copy(alpha = 0.12f))
            for (i in 1..3) {
                val y = h * (i / 4.2f)
                drawLine(
                    color = ChampagneGold.copy(alpha = 0.08f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }
    }
}

internal fun DrawScope.drawProviderCraft(
    provider: AviatorProvider,
    center: Offset,
    isCrashed: Boolean,
    themeColor: Color,
    accentColor: Color,
    hoverPulse: Float
) {
    val bodyTint = if (isCrashed) NeonRed else themeColor
    val trimTint = if (isCrashed) Color(0xFFFF8A80) else accentColor
    val tiltDeg = if (isCrashed) 24f else -11f

    rotate(degrees = tiltDeg, pivot = center) {
        when (provider) {
            AviatorProvider.SPRIBE -> {
                // Red Propeller Airplane silhouette
                val p = Path().apply {
                    moveTo(center.x - 18.dp.toPx(), center.y + 2.dp.toPx())
                    lineTo(center.x + 10.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(center.x + 20.dp.toPx(), center.y - 1.dp.toPx())
                    lineTo(center.x + 10.dp.toPx(), center.y + 5.dp.toPx())
                    lineTo(center.x - 14.dp.toPx(), center.y + 7.dp.toPx())
                    close()
                }
                drawPath(path = p, color = bodyTint)
                // Tail fin
                val tail = Path().apply {
                    moveTo(center.x - 17.dp.toPx(), center.y + 2.dp.toPx())
                    lineTo(center.x - 21.dp.toPx(), center.y - 10.dp.toPx())
                    lineTo(center.x - 11.dp.toPx(), center.y)
                    close()
                }
                drawPath(path = tail, color = trimTint)
                // Top wing
                val wing = Path().apply {
                    moveTo(center.x - 2.dp.toPx(), center.y - 2.dp.toPx())
                    lineTo(center.x - 8.dp.toPx(), center.y - 13.dp.toPx())
                    lineTo(center.x + 3.dp.toPx(), center.y - 4.dp.toPx())
                    close()
                }
                drawPath(path = wing, color = Color.White.copy(alpha = 0.9f))
                // Spinning nose propeller
                drawLine(
                    color = ChampagneGold,
                    start = Offset(center.x + 20.dp.toPx(), center.y - 9.dp.toPx()),
                    end = Offset(center.x + 20.dp.toPx(), center.y + 7.dp.toPx()),
                    strokeWidth = 2.4.dp.toPx()
                )
            }

            AviatorProvider.TURBO_JETX -> {
                // Supersonic Fighter Jet with twin orange afterburners
                val flameLen = 14.dp.toPx() + (hoverPulse * 1.2f)
                drawOval(
                    color = Color(0xFFFF6D00).copy(alpha = 0.85f),
                    topLeft = Offset(center.x - 24.dp.toPx() - flameLen * 0.5f, center.y - 3.dp.toPx()),
                    size = Size(flameLen, 6.dp.toPx())
                )
                val jet = Path().apply {
                    moveTo(center.x + 22.dp.toPx(), center.y)
                    lineTo(center.x - 12.dp.toPx(), center.y - 7.dp.toPx())
                    lineTo(center.x - 20.dp.toPx(), center.y - 13.dp.toPx())
                    lineTo(center.x - 15.dp.toPx(), center.y)
                    lineTo(center.x - 20.dp.toPx(), center.y + 11.dp.toPx())
                    lineTo(center.x - 10.dp.toPx(), center.y + 5.dp.toPx())
                    close()
                }
                drawPath(path = jet, color = bodyTint)
                drawOval(
                    color = Color(0xFFE0F7FA),
                    topLeft = Offset(center.x + 2.dp.toPx(), center.y - 3.dp.toPx()),
                    size = Size(10.dp.toPx(), 4.dp.toPx())
                )
            }

            AviatorProvider.PRAGMATIC_SPACEMAN -> {
                // Floating Astronaut Spaceman with jetpack & golden visor
                // Jetpack flame
                drawCircle(
                    color = Color(0xFF00E5FF).copy(alpha = 0.7f),
                    radius = (6.dp.toPx() + hoverPulse * 0.4f).coerceAtLeast(3.dp.toPx()),
                    center = Offset(center.x - 15.dp.toPx(), center.y + 7.dp.toPx())
                )
                // Jetpack
                drawRoundRect(
                    color = trimTint,
                    topLeft = Offset(center.x - 13.dp.toPx(), center.y - 4.dp.toPx()),
                    size = Size(7.dp.toPx(), 13.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                // Suit torso
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(center.x - 6.dp.toPx(), center.y - 4.dp.toPx()),
                    size = Size(12.dp.toPx(), 14.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                // Helmet
                drawCircle(
                    color = Color.White,
                    radius = 8.5.dp.toPx(),
                    center = Offset(center.x + 2.dp.toPx(), center.y - 10.dp.toPx())
                )
                // Reflective golden visor
                drawOval(
                    color = if (isCrashed) NeonRed else ChampagneGold,
                    topLeft = Offset(center.x - 1.dp.toPx(), center.y - 14.dp.toPx()),
                    size = Size(10.dp.toPx(), 7.dp.toPx())
                )
            }

            AviatorProvider.SMARTSOFT_BALLOON -> {
                // Hot-Air Balloon (upright tilt corrected inside)
                rotate(degrees = -tiltDeg, pivot = center) {
                    // Balloon envelope
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f), bodyTint, Color(0xFF01579B)),
                            center = Offset(center.x - 3.dp.toPx(), center.y - 12.dp.toPx()),
                            radius = 16.dp.toPx()
                        ),
                        radius = 14.dp.toPx(),
                        center = Offset(center.x, center.y - 8.dp.toPx())
                    )
                    // Gold equatorial stripe
                    drawLine(
                        color = ChampagneGold,
                        start = Offset(center.x - 13.dp.toPx(), center.y - 8.dp.toPx()),
                        end = Offset(center.x + 13.dp.toPx(), center.y - 8.dp.toPx()),
                        strokeWidth = 2.5.dp.toPx()
                    )
                    // Suspension cables
                    drawLine(
                        color = Color.White.copy(alpha = 0.7f),
                        start = Offset(center.x - 7.dp.toPx(), center.y + 4.dp.toPx()),
                        end = Offset(center.x - 4.dp.toPx(), center.y + 12.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.7f),
                        start = Offset(center.x + 7.dp.toPx(), center.y + 4.dp.toPx()),
                        end = Offset(center.x + 4.dp.toPx(), center.y + 12.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Burner flame
                    drawCircle(
                        color = Color(0xFFFFAB00),
                        radius = 3.dp.toPx(),
                        center = Offset(center.x, center.y + 8.dp.toPx())
                    )
                    // Basket
                    drawRoundRect(
                        color = Color(0xFFD88C3A),
                        topLeft = Offset(center.x - 5.dp.toPx(), center.y + 11.dp.toPx()),
                        size = Size(10.dp.toPx(), 7.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }

            AviatorProvider.BET_CRASH -> {
                // High-Octane Neon Rocket with emerald stabilizer fins
                val plume = 15.dp.toPx() + (hoverPulse * 1.1f)
                drawOval(
                    color = Color(0xFF00E5FF).copy(alpha = 0.85f),
                    topLeft = Offset(center.x - 24.dp.toPx() - plume * 0.45f, center.y - 3.5.dp.toPx()),
                    size = Size(plume, 7.dp.toPx())
                )
                // Rocket body
                val rocket = Path().apply {
                    moveTo(center.x + 22.dp.toPx(), center.y)
                    lineTo(center.x + 7.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(center.x - 16.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(center.x - 16.dp.toPx(), center.y + 6.dp.toPx())
                    lineTo(center.x + 7.dp.toPx(), center.y + 6.dp.toPx())
                    close()
                }
                drawPath(path = rocket, color = Color.White)
                // Nose cone
                val nose = Path().apply {
                    moveTo(center.x + 22.dp.toPx(), center.y)
                    lineTo(center.x + 8.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(center.x + 8.dp.toPx(), center.y + 6.dp.toPx())
                    close()
                }
                drawPath(path = nose, color = bodyTint)
                // Top & bottom emerald fins
                val topFin = Path().apply {
                    moveTo(center.x - 8.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(center.x - 19.dp.toPx(), center.y - 13.dp.toPx())
                    lineTo(center.x - 16.dp.toPx(), center.y - 6.dp.toPx())
                    close()
                }
                val botFin = Path().apply {
                    moveTo(center.x - 8.dp.toPx(), center.y + 6.dp.toPx())
                    lineTo(center.x - 19.dp.toPx(), center.y + 13.dp.toPx())
                    lineTo(center.x - 16.dp.toPx(), center.y + 6.dp.toPx())
                    close()
                }
                drawPath(path = topFin, color = bodyTint)
                drawPath(path = botFin, color = bodyTint)
                // Porthole window
                drawCircle(
                    color = trimTint,
                    radius = 3.2.dp.toPx(),
                    center = Offset(center.x + 1.dp.toPx(), center.y)
                )
            }

            AviatorProvider.EAGLE_CRASH -> {
                // Animated Golden Soaring Eagle with flapping wings & fiery crest
                val flap = hoverPulse * 1.4f
                // Tail feathers fan
                val tailFeathers = Path().apply {
                    moveTo(center.x - 10.dp.toPx(), center.y + 1.dp.toPx())
                    lineTo(center.x - 24.dp.toPx(), center.y - 4.dp.toPx())
                    lineTo(center.x - 21.dp.toPx(), center.y + 2.dp.toPx())
                    lineTo(center.x - 23.dp.toPx(), center.y + 8.dp.toPx())
                    lineTo(center.x - 9.dp.toPx(), center.y + 5.dp.toPx())
                    close()
                }
                drawPath(path = tailFeathers, color = trimTint)

                // Back wing (swept upward with animated flap)
                val upperWing = Path().apply {
                    moveTo(center.x - 4.dp.toPx(), center.y - 2.dp.toPx())
                    lineTo(center.x - 18.dp.toPx(), center.y - 20.dp.toPx() - flap)
                    lineTo(center.x - 2.dp.toPx(), center.y - 14.dp.toPx() - flap * 0.6f)
                    lineTo(center.x + 8.dp.toPx(), center.y - 4.dp.toPx())
                    close()
                }
                drawPath(path = upperWing, color = ChampagneGold)

                // Eagle body
                val body = Path().apply {
                    moveTo(center.x - 12.dp.toPx(), center.y + 2.dp.toPx())
                    lineTo(center.x + 5.dp.toPx(), center.y - 6.dp.toPx())
                    lineTo(center.x + 16.dp.toPx(), center.y - 2.dp.toPx())
                    lineTo(center.x + 8.dp.toPx(), center.y + 5.dp.toPx())
                    lineTo(center.x - 9.dp.toPx(), center.y + 6.dp.toPx())
                    close()
                }
                drawPath(path = body, color = bodyTint)

                // Front wing (lower golden sweep)
                val lowerWing = Path().apply {
                    moveTo(center.x - 2.dp.toPx(), center.y + 1.dp.toPx())
                    lineTo(center.x - 13.dp.toPx(), center.y - 11.dp.toPx() + flap * 0.7f)
                    lineTo(center.x + 2.dp.toPx(), center.y - 5.dp.toPx() + flap * 0.4f)
                    close()
                }
                drawPath(path = lowerWing, color = Color.White.copy(alpha = 0.85f))

                // Eagle head & sharp golden beak
                drawCircle(
                    color = Color.White,
                    radius = 5.2.dp.toPx(),
                    center = Offset(center.x + 14.dp.toPx(), center.y - 3.dp.toPx())
                )
                val beak = Path().apply {
                    moveTo(center.x + 18.dp.toPx(), center.y - 5.dp.toPx())
                    lineTo(center.x + 25.dp.toPx(), center.y - 2.dp.toPx())
                    lineTo(center.x + 22.dp.toPx(), center.y + 2.dp.toPx())
                    lineTo(center.x + 17.dp.toPx(), center.y)
                    close()
                }
                drawPath(path = beak, color = ChampagneGold)
                drawCircle(
                    color = if (isCrashed) NeonRed else Color(0xFF1B1B1B),
                    radius = 1.4.dp.toPx(),
                    center = Offset(center.x + 15.5.dp.toPx(), center.y - 4.dp.toPx())
                )
            }
        }
    }
}
