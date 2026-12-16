package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.R
import com.example.data.GameRepository
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private enum class DuelRoundPhase {
    BETTING,
    FLYING,
    CRASHED
}

private data class DuelBetSlotState(
    val betAmount: Double = 100.0,
    val activeBet: Double? = null,
    val queuedBet: Double? = null,
    val cashedOutAt: Double? = null,
    val wonAmount: Double = 0.0
)

private val CanyonSkyTop = Color(0xFF332645)
private val CanyonSkyMid = Color(0xFF7B546B)
private val CanyonSkyWarm = Color(0xFFD08362)
private val CanyonCliffDark = Color(0xFF3C1C23)
private val CanyonCliffMid = Color(0xFF632B2C)
private val WesternWoodDark = Color(0xFF4A2511)
private val WesternWoodMid = Color(0xFF7C441E)
private val WesternWoodLight = Color(0xFF9F5B28)
private val WesternLeather = Color(0xFFE3D5BE)
private val WesternLeatherBorder = Color(0xFF987D59)
private val SheriffBlue = Color(0xFF2E6B8A)
private val SheriffBlueDark = Color(0xFF1D4960)
private val MainGold = Color(0xFFE0B23B)
private val MainGoldDark = Color(0xFFB5861D)
private val BanditCrimson = Color(0xFFA7324B)
private val BanditCrimsonDark = Color(0xFF751D30)
private val HeaderCrimson = Color(0xFF9E161E)

@Composable
fun CrashDuelXScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit
) {
    BackHandler { onBack() }

    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val balance = currentUser?.wallet?.totalBalance ?: 0.0

    var soundEnabled by remember { mutableStateOf(true) }
    var showFullHistoryDialog by remember { mutableStateOf(false) }
    var expandRecentGrid by remember { mutableStateOf(true) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var liveClock by remember { mutableStateOf("14 : 22 : 24") }

    // 3 Independent Slots: Sheriff (Left), Main Pot (Center), Bandit (Right)
    var sheriffSlot by remember { mutableStateOf(DuelBetSlotState(betAmount = 100.0)) }
    var mainSlot by remember { mutableStateOf(DuelBetSlotState(betAmount = 300.0)) }
    var banditSlot by remember { mutableStateOf(DuelBetSlotState(betAmount = 100.0)) }

    // Round Engine State
    var phase by remember { mutableStateOf(DuelRoundPhase.BETTING) }
    var countdownSeconds by remember { mutableIntStateOf(5) }

    var mainMultiplier by remember { mutableDoubleStateOf(1.00) }
    var sheriffMultiplier by remember { mutableDoubleStateOf(1.00) }
    var banditMultiplier by remember { mutableDoubleStateOf(1.00) }

    var sheriffCrashed by remember { mutableStateOf(false) }
    var banditCrashed by remember { mutableStateOf(false) }

    var targetMainCrash by remember { mutableDoubleStateOf(3.85) }
    var targetSheriffCrash by remember { mutableDoubleStateOf(7.03) }
    var targetBanditCrash by remember { mutableDoubleStateOf(1.84) }

    var recentMultipliers by remember {
        mutableStateOf(
            listOf(
                17.16, 1.38, 1.05, 1.27,
                3.18, 10.56, 1.02, 3.82,
                1.64, 3.99, 3.88, 1.36,
                2.13, 2.75, 2.83, 1.69
            )
        )
    }

    val toneGen = remember {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 65)
        } catch (_: Exception) {
            null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                toneGen?.release()
            } catch (_: Exception) {
            }
        }
    }

    fun playCue(tone: Int, durationMs: Int = 90) {
        if (!soundEnabled) return
        try {
            toneGen?.startTone(tone, durationMs)
        } catch (_: Exception) {
        }
    }

    // Clock ticker
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH : mm : ss", Locale.getDefault())
        while (true) {
            liveClock = fmt.format(Date())
            delay(1000L)
        }
    }

    fun computeRoundCrashTargets(hasPlayerBet: Boolean): Triple<Double, Double, Double> {
        val mode = adminConfig.crashDuelXOutcomeMode
        return when {
            mode == "PLAYER_WIN" -> {
                val mainT = (5.0 + Random.nextDouble() * 14.0)
                val sheriffT = (3.5 + Random.nextDouble() * 9.0)
                val banditT = (3.0 + Random.nextDouble() * 8.5)
                Triple(mainT, sheriffT, banditT)
            }
            mode == "HOUSE_WIN" && hasPlayerBet -> {
                val mainT = 1.03 + Random.nextDouble() * 0.25
                val sheriffT = 1.02 + Random.nextDouble() * 0.28
                val banditT = 1.04 + Random.nextDouble() * 0.26
                Triple(mainT, sheriffT, banditT)
            }
            else -> {
                fun rollFair(maxCap: Double): Double {
                    val r = Random.nextDouble().coerceIn(0.015, 0.999)
                    val raw = (0.97 / (1.0 - r))
                    return raw.coerceIn(1.02, maxCap)
                }
                Triple(rollFair(28.0), rollFair(16.0), rollFair(16.0))
            }
        }
    }

    // Main Continuous Duel Loop
    LaunchedEffect(Unit) {
        while (true) {
            phase = DuelRoundPhase.BETTING
            mainMultiplier = 1.00
            sheriffMultiplier = 1.00
            banditMultiplier = 1.00
            sheriffCrashed = false
            banditCrashed = false

            // Convert queued bets into active bets cleanly
            val sQueued = sheriffSlot.queuedBet
            val mQueued = mainSlot.queuedBet
            val bQueued = banditSlot.queuedBet

            if (sQueued != null) {
                if (repository.deductBetAmount(sQueued, "CrashDuelX Sheriff Bet")) {
                    sheriffSlot = sheriffSlot.copy(activeBet = sQueued, queuedBet = null, cashedOutAt = null, wonAmount = 0.0)
                } else {
                    sheriffSlot = sheriffSlot.copy(queuedBet = null)
                    statusBanner = "Insufficient balance for queued Sheriff bet"
                }
            } else {
                sheriffSlot = sheriffSlot.copy(cashedOutAt = null, wonAmount = 0.0)
            }

            if (mQueued != null) {
                if (repository.deductBetAmount(mQueued, "CrashDuelX Main Pot Bet")) {
                    mainSlot = mainSlot.copy(activeBet = mQueued, queuedBet = null, cashedOutAt = null, wonAmount = 0.0)
                } else {
                    mainSlot = mainSlot.copy(queuedBet = null)
                    statusBanner = "Insufficient balance for queued Main Pot bet"
                }
            } else {
                mainSlot = mainSlot.copy(cashedOutAt = null, wonAmount = 0.0)
            }

            if (bQueued != null) {
                if (repository.deductBetAmount(bQueued, "CrashDuelX Outlaw Bet")) {
                    banditSlot = banditSlot.copy(activeBet = bQueued, queuedBet = null, cashedOutAt = null, wonAmount = 0.0)
                } else {
                    banditSlot = banditSlot.copy(queuedBet = null)
                    statusBanner = "Insufficient balance for queued Outlaw bet"
                }
            } else {
                banditSlot = banditSlot.copy(cashedOutAt = null, wonAmount = 0.0)
            }

            for (sec in 5 downTo 1) {
                countdownSeconds = sec
                delay(1000L)
            }

            // Start Duel Flight!
            val hasAnyBet = sheriffSlot.activeBet != null || mainSlot.activeBet != null || banditSlot.activeBet != null
            val (tMain, tSheriff, tBandit) = computeRoundCrashTargets(hasAnyBet)
            targetMainCrash = tMain
            targetSheriffCrash = tSheriff
            targetBanditCrash = tBandit
            phase = DuelRoundPhase.FLYING
            statusBanner = null

            val startMs = System.currentTimeMillis()
            while (phase == DuelRoundPhase.FLYING) {
                val elapsedSec = (System.currentTimeMillis() - startMs) / 1000.0
                val nextMain = (1.0 * 1.15.pow(elapsedSec)).let { (kotlin.math.round(it * 100.0) / 100.0) }
                val nextSheriff = (1.0 * 1.19.pow(elapsedSec)).let { (kotlin.math.round(it * 100.0) / 100.0) }
                val nextBandit = (1.0 * 1.13.pow(elapsedSec)).let { (kotlin.math.round(it * 100.0) / 100.0) }

                if (!sheriffCrashed) {
                    if (nextSheriff >= targetSheriffCrash) {
                        sheriffCrashed = true
                        sheriffMultiplier = (kotlin.math.round(targetSheriffCrash * 100.0) / 100.0)
                        if (sheriffSlot.activeBet != null && sheriffSlot.cashedOutAt == null) {
                            sheriffSlot = sheriffSlot.copy(activeBet = null)
                        }
                    } else {
                        sheriffMultiplier = nextSheriff
                    }
                }

                if (!banditCrashed) {
                    if (nextBandit >= targetBanditCrash) {
                        banditCrashed = true
                        banditMultiplier = (kotlin.math.round(targetBanditCrash * 100.0) / 100.0)
                        if (banditSlot.activeBet != null && banditSlot.cashedOutAt == null) {
                            banditSlot = banditSlot.copy(activeBet = null)
                        }
                    } else {
                        banditMultiplier = nextBandit
                    }
                }

                if (nextMain >= targetMainCrash) {
                    mainMultiplier = (kotlin.math.round(targetMainCrash * 100.0) / 100.0)
                    phase = DuelRoundPhase.CRASHED
                    playCue(ToneGenerator.TONE_SUP_ERROR, 180)
                    if (mainSlot.activeBet != null && mainSlot.cashedOutAt == null) {
                        mainSlot = mainSlot.copy(activeBet = null)
                    }
                    if (!sheriffCrashed) {
                        sheriffCrashed = true
                        if (sheriffSlot.activeBet != null && sheriffSlot.cashedOutAt == null) {
                            sheriffSlot = sheriffSlot.copy(activeBet = null)
                        }
                    }
                    if (!banditCrashed) {
                        banditCrashed = true
                        if (banditSlot.activeBet != null && banditSlot.cashedOutAt == null) {
                            banditSlot = banditSlot.copy(activeBet = null)
                        }
                    }
                    recentMultipliers = (listOf(mainMultiplier) + recentMultipliers).take(16)
                    break
                } else {
                    mainMultiplier = nextMain
                }
                delay(65L)
            }

            delay(2200L)
        }
    }

    fun handleSlotAction(slotKey: String) {
        val slot = when (slotKey) {
            "SHERIFF" -> sheriffSlot
            "OUTLAW" -> banditSlot
            else -> mainSlot
        }
        val setSlot: (DuelBetSlotState) -> Unit = { updated ->
            when (slotKey) {
                "SHERIFF" -> sheriffSlot = updated
                "OUTLAW" -> banditSlot = updated
                else -> mainSlot = updated
            }
        }
        val slotTitle = when (slotKey) {
            "SHERIFF" -> "Sheriff"
            "OUTLAW" -> "Outlaw"
            else -> "Main Pot"
        }
        val isSlotCrashed = when (slotKey) {
            "SHERIFF" -> sheriffCrashed || phase == DuelRoundPhase.CRASHED
            "OUTLAW" -> banditCrashed || phase == DuelRoundPhase.CRASHED
            else -> phase == DuelRoundPhase.CRASHED
        }
        val currentMult = when (slotKey) {
            "SHERIFF" -> sheriffMultiplier
            "OUTLAW" -> banditMultiplier
            else -> mainMultiplier
        }

        // 1. Live Cashout during FLYING
        if (phase == DuelRoundPhase.FLYING && slot.activeBet != null && slot.cashedOutAt == null && !isSlotCrashed) {
            val stake = slot.activeBet
            val payout = (kotlin.math.round(stake * currentMult * 100.0) / 100.0)
            repository.recordWin(
                payout,
                "CrashDuelX $slotTitle Cashout (${String.format(Locale.US, "%.2f", currentMult)}x)"
            )
            setSlot(slot.copy(activeBet = null, cashedOutAt = currentMult, wonAmount = payout))
            statusBanner = "🎉 $slotTitle Cashed Out ₹${String.format(Locale.US, "%.2f", payout)} @ ${String.format(Locale.US, "%.2f", currentMult)}x!"
            playCue(ToneGenerator.TONE_PROP_ACK, 140)
            return
        }

        // 2. Cancel bet during BETTING phase
        if (phase == DuelRoundPhase.BETTING && slot.activeBet != null) {
            repository.recordWin(slot.activeBet, "CrashDuelX $slotTitle Bet Cancelled")
            setSlot(slot.copy(activeBet = null))
            statusBanner = "$slotTitle bet cancelled & refunded"
            playCue(ToneGenerator.TONE_PROP_BEEP, 60)
            return
        }

        // 3. Cancel queued bet for next round
        if (slot.queuedBet != null) {
            setSlot(slot.copy(queuedBet = null))
            statusBanner = "$slotTitle next-round queue cancelled"
            playCue(ToneGenerator.TONE_PROP_BEEP, 60)
            return
        }

        // 4. Place immediate bet during BETTING or Queue during FLYING/CRASHED
        val stake = slot.betAmount
        if (balance < stake) {
            statusBanner = "Low balance! Top-up ₹${stake.toInt()} to play."
            onNavigateToWallet()
            return
        }
        if (phase == DuelRoundPhase.BETTING) {
            if (repository.deductBetAmount(stake, "CrashDuelX $slotTitle Bet")) {
                setSlot(slot.copy(activeBet = stake, cashedOutAt = null, wonAmount = 0.0))
                statusBanner = "✅ ₹${stake.toInt()} placed on $slotTitle!"
                playCue(ToneGenerator.TONE_PROP_BEEP2, 80)
            } else {
                statusBanner = "Insufficient balance"
            }
        } else {
            setSlot(slot.copy(queuedBet = stake))
            statusBanner = "⏳ ₹${stake.toInt()} queued on $slotTitle for next round"
            playCue(ToneGenerator.TONE_PROP_BEEP, 70)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "duel_tug")
    val tugOscillation by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tug_pull"
    )
    val sunPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sun_pulse"
    )

    val totalActiveBet = (mainSlot.activeBet ?: 0.0) +
        (sheriffSlot.activeBet ?: 0.0) +
        (banditSlot.activeBet ?: 0.0) +
        (mainSlot.queuedBet ?: 0.0) +
        (sheriffSlot.queuedBet ?: 0.0) +
        (banditSlot.queuedBet ?: 0.0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CanyonSkyTop, CanyonSkyMid, CanyonSkyWarm, CanyonCliffDark)
                )
            )
            .testTag("crash_duel_x_screen")
    ) {
        // Full-Screen Wild West Canyon + Tug-of-War Animated Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawWildWestCanyonScene(
                phase = phase,
                tugPhase = tugOscillation,
                sunScale = sunPulse,
                sheriffAlive = !sheriffCrashed,
                banditAlive = !banditCrashed
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top CrashDuelX Header Bar (Crimson & Black SmartSoft Bar)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HeaderCrimson)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_crash_duel_x_logo_1797411813394),
                            contentDescription = "CrashDuelX Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .border(1.dp, GoldPrimary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CrashDuelX",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { soundEnabled = !soundEnabled },
                            modifier = Modifier.testTag("crash_duel_x_sound_btn")
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Toggle Sound",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        TextButton(
                            onClick = onBack,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("crash_duel_x_exit_btn")
                        ) {
                            Text(
                                text = "EXIT",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "S  SMARTSOFT GAMING",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = liveClock,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Scroll-safe Game Arena & Controls
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Rustic Western Wooden Sign Banner "CRASH DUEL X"
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(WesternWoodMid, WesternWoodDark)
                            )
                        )
                        .border(2.5.dp, Color(0xFFD2A56B), RoundedCornerShape(10.dp))
                        .padding(vertical = 6.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "CRASH",
                            color = Color(0xFFFFE5B4),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            letterSpacing = 2.sp,
                            lineHeight = 20.sp
                        )
                        Text(
                            text = "DUEL X",
                            color = Color(0xFFFFD54F),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            letterSpacing = 2.sp,
                            lineHeight = 20.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Recent Multipliers 4-Column Pill Strip + Collapse/Expand History Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(0.92f),
                    verticalAlignment = Alignment.Top
                ) {
                    val visibleRows = if (expandRecentGrid) 4 else 1
                    val gridItems = recentMultipliers.take(visibleRows * 4).chunked(4)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        gridItems.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowItems.forEach { mult ->
                                    val isHigh = mult >= 2.0
                                    Surface(
                                        color = Color(0xCC21161C),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (isHigh) Color(0xFF42A5F5).copy(alpha = 0.65f) else Color(0xFFEF5350).copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.2f", mult)}X",
                                            color = if (isHigh) Color(0xFF64B5F6) else Color(0xFFFF5252),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier.padding(vertical = 3.dp, horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { expandRecentGrid = !expandRecentGrid },
                        modifier = Modifier.testTag("crash_duel_x_toggle_grid_btn")
                    ) {
                        Icon(
                            imageVector = if (expandRecentGrid) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle Recent Multipliers",
                            tint = Color(0xFFFFE0B2),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Glowing Center Sun Orb Displaying Live Multiplier / Countdown / Crash
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            Color(0xFFFFFFFF),
                                            Color(0xFFFFF8E1),
                                            Color(0xFFFFD54F).copy(alpha = 0.35f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when (phase) {
                                DuelRoundPhase.BETTING -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "DUEL STARTS",
                                            color = Color(0xFF5D4037),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = "${countdownSeconds}s",
                                            color = Color(0xFFE65100),
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 34.sp
                                        )
                                    }
                                }
                                DuelRoundPhase.FLYING -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = String.format(Locale.US, "%.2f", mainMultiplier),
                                            color = Color(0xFF2E7D32),
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 34.sp
                                        )
                                        Text(
                                            text = "X",
                                            color = Color(0xFF2E7D32),
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 20.sp
                                        )
                                    }
                                }
                                DuelRoundPhase.CRASHED -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "SNAPPED!",
                                            color = Color(0xFFC62828),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = "${String.format(Locale.US, "%.2f", mainMultiplier)}X",
                                            color = Color(0xFFC62828),
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 26.sp
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = statusBanner != null) {
                            Surface(
                                color = Color(0xDD1A110B),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GoldPrimary),
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Text(
                                    text = statusBanner.orEmpty(),
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // 3 Authentic CrashDuelX Betting Panels (Left Sheriff, Center Gold Pot, Right Outlaw)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // LEFT PANEL: SHERIFF (BLUE)
                    SideFactionBetPanel(
                        modifier = Modifier.weight(1f),
                        multiplier = sheriffMultiplier,
                        crashed = sheriffCrashed || phase == DuelRoundPhase.CRASHED,
                        phase = phase,
                        slot = sheriffSlot,
                        accentColor = SheriffBlue,
                        darkAccent = SheriffBlueDark,
                        badgeSymbol = "★",
                        betTestTag = "crash_duel_x_sheriff_bet_btn",
                        onStepAmount = { delta ->
                            sheriffSlot = sheriffSlot.copy(
                                betAmount = (sheriffSlot.betAmount + delta).coerceIn(10.0, 50000.0)
                            )
                        },
                        onActionClick = { handleSlotAction("SHERIFF") }
                    )

                    // CENTER PANEL: MAIN GOLD POT
                    CenterMainPotBetPanel(
                        modifier = Modifier.weight(1.06f),
                        multiplier = mainMultiplier,
                        phase = phase,
                        slot = mainSlot,
                        betTestTag = "crash_duel_x_main_bet_btn",
                        onStepAmount = { delta ->
                            mainSlot = mainSlot.copy(
                                betAmount = (mainSlot.betAmount + delta).coerceIn(10.0, 100000.0)
                            )
                        },
                        onActionClick = { handleSlotAction("MAIN") }
                    )

                    // RIGHT PANEL: OUTLAW / BANDIT (CRIMSON)
                    SideFactionBetPanel(
                        modifier = Modifier.weight(1f),
                        multiplier = banditMultiplier,
                        crashed = banditCrashed || phase == DuelRoundPhase.CRASHED,
                        phase = phase,
                        slot = banditSlot,
                        accentColor = BanditCrimson,
                        darkAccent = BanditCrimsonDark,
                        badgeSymbol = "🤠",
                        betTestTag = "crash_duel_x_bandit_bet_btn",
                        onStepAmount = { delta ->
                            banditSlot = banditSlot.copy(
                                betAmount = (banditSlot.betAmount + delta).coerceIn(10.0, 50000.0)
                            )
                        },
                        onActionClick = { handleSlotAction("OUTLAW") }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Bottom Wooden Planks Bar (History, Balance, Total Bet, Home)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAA25120A))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = WesternWoodDark,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, Color(0xFFD7A86E)),
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { showFullHistoryDialog = true }
                        .testTag("crash_duel_x_history_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Round History",
                            tint = Color(0xFFFFE5B4),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // BALANCE Wooden Plank
                Surface(
                    color = WesternWoodLight,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFD7A86E)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { onNavigateToWallet() }
                        .testTag("crash_duel_x_balance_plank")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "BALANCE",
                            color = Color(0xFFFFD54F),
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", balance)} INR",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                }

                // TOTAL BET Wooden Plank
                Surface(
                    color = WesternWoodLight,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFD7A86E)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "TOTAL BET",
                            color = Color(0xFFFFD54F),
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", totalActiveBet)} INR",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = WesternWoodLight,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFFE0B2)),
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onBack() }
                        .testTag("crash_duel_x_home_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Back to Lobby",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    if (showFullHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showFullHistoryDialog = false },
            containerColor = DarkSurface,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CrashDuelX History",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = { showFullHistoryDialog = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    InGameBetHistorySection(
                        screen = AppScreen.CRASH_DUEL_X,
                        repository = repository
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullHistoryDialog = false }) {
                    Text("Close", color = GoldPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SideFactionBetPanel(
    modifier: Modifier,
    multiplier: Double,
    crashed: Boolean,
    phase: DuelRoundPhase,
    slot: DuelBetSlotState,
    accentColor: Color,
    darkAccent: Color,
    badgeSymbol: String,
    betTestTag: String,
    onStepAmount: (Double) -> Unit,
    onActionClick: () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Live Multiplier Pill + Sheriff/Outlaw Emblem
        Surface(
            color = if (crashed && phase != DuelRoundPhase.BETTING) darkAccent.copy(alpha = 0.72f) else accentColor,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (phase == DuelRoundPhase.BETTING) "READY" else "${String.format(Locale.US, "%.2f", multiplier)}x",
                    color = if (crashed && phase != DuelRoundPhase.BETTING) Color(0xFFFFCDD2) else Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Surface(
                    color = WesternLeather,
                    shape = CircleShape,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = badgeSymbol,
                            color = accentColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Stitched Beige Leather Card
        Surface(
            color = WesternLeather,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, WesternLeatherBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Stepper - Amount +
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFD5C3A5))
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onStepAmount(-50.0) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease Bet", tint = Color(0xFF4E342E), modifier = Modifier.size(16.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%.0f", slot.betAmount),
                            color = Color(0xFF3E2723),
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "INR",
                            color = Color(0xFF5D4037),
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onStepAmount(50.0) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase Bet", tint = Color(0xFF4E342E), modifier = Modifier.size(16.dp))
                    }
                }

                // Action Button (BET / CANCEL / CASHOUT / BET NEXT ROUND)
                val (btnLabel, btnColor) = computeDuelSlotButton(slot, phase, crashed, multiplier, accentColor)
                Surface(
                    color = btnColor,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onActionClick() }
                        .testTag(betTestTag)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = btnLabel,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterMainPotBetPanel(
    modifier: Modifier,
    multiplier: Double,
    phase: DuelRoundPhase,
    slot: DuelBetSlotState,
    betTestTag: String,
    onStepAmount: (Double) -> Unit,
    onActionClick: () -> Unit
) {
    Surface(
        color = WesternLeather,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.8.dp, WesternLeatherBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Amount Stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFD5C3A5))
                    .padding(horizontal = 2.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onStepAmount(-100.0) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease Main Bet", tint = Color(0xFF4E342E), modifier = Modifier.size(16.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%.0f", slot.betAmount),
                        color = Color(0xFF3E2723),
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "INR",
                        color = Color(0xFF5D4037),
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onStepAmount(100.0) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase Main Bet", tint = Color(0xFF4E342E), modifier = Modifier.size(16.dp))
                }
            }

            // Big Circular Gold Stitched Center Button
            val (btnLabel, btnColor) = computeDuelSlotButton(
                slot = slot,
                phase = phase,
                crashed = phase == DuelRoundPhase.CRASHED,
                multiplier = multiplier,
                defaultColor = MainGold
            )
            Surface(
                color = btnColor,
                shape = CircleShape,
                border = BorderStroke(2.dp, Color(0xFFFFF3C4)),
                modifier = Modifier
                    .size(94.dp)
                    .clip(CircleShape)
                    .clickable { onActionClick() }
                    .testTag(betTestTag)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(8.dp)
                ) {
                    Text(
                        text = btnLabel,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun computeDuelSlotButton(
    slot: DuelBetSlotState,
    phase: DuelRoundPhase,
    crashed: Boolean,
    multiplier: Double,
    defaultColor: Color
): Pair<String, Color> {
    if (phase == DuelRoundPhase.FLYING && slot.activeBet != null && slot.cashedOutAt == null && !crashed) {
        val payout = slot.activeBet * multiplier
        return "CASHOUT\n₹${String.format(Locale.US, "%.0f", payout)}" to Color(0xFF2E7D32)
    }
    if (phase == DuelRoundPhase.BETTING && slot.activeBet != null) {
        return "CANCEL\n₹${slot.activeBet.toInt()}" to Color(0xFFD84315)
    }
    if (slot.queuedBet != null) {
        return "CANCEL\nQUEUE" to Color(0xFFE65100)
    }
    if (phase == DuelRoundPhase.BETTING) {
        return "BET\n₹${slot.betAmount.toInt()}" to defaultColor
    }
    return "BET\nNEXT ROUND" to defaultColor
}

private fun DrawScope.drawWildWestCanyonScene(
    phase: DuelRoundPhase,
    tugPhase: Float,
    sunScale: Float,
    sheriffAlive: Boolean,
    banditAlive: Boolean
) {
    val w = size.width
    val h = size.height
    val cliffY = h * 0.56f
    val tugShift = if (phase == DuelRoundPhase.FLYING) tugPhase * (w * 0.028f) else 0f

    // Warm sun glow halo in center
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x55FFF9C4),
                Color(0x22FFD54F),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, h * 0.37f),
            radius = w * 0.42f * sunScale
        ),
        center = Offset(w * 0.5f, h * 0.37f),
        radius = w * 0.42f * sunScale
    )

    // Left Canyon Cliff
    val leftCliff = Path().apply {
        moveTo(0f, h * 0.14f)
        lineTo(w * 0.09f, h * 0.28f)
        lineTo(w * 0.14f, h * 0.48f)
        lineTo(w * 0.39f, cliffY)
        lineTo(w * 0.36f, h * 0.72f)
        lineTo(w * 0.25f, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = leftCliff,
        brush = Brush.verticalGradient(listOf(CanyonCliffMid, CanyonCliffDark))
    )

    // Right Canyon Cliff
    val rightCliff = Path().apply {
        moveTo(w, h * 0.12f)
        lineTo(w * 0.90f, h * 0.29f)
        lineTo(w * 0.85f, h * 0.49f)
        lineTo(w * 0.61f, cliffY)
        lineTo(w * 0.65f, h * 0.74f)
        lineTo(w * 0.76f, h)
        lineTo(w, h)
        close()
    }
    drawPath(
        path = rightCliff,
        brush = Brush.verticalGradient(listOf(CanyonCliffMid, CanyonCliffDark))
    )

    // Tug-of-War Rope across canyon
    val leftAnchor = Offset(w * 0.30f + tugShift, cliffY - 26f)
    val rightAnchor = Offset(w * 0.70f + tugShift, cliffY - 26f)
    val sackTop = Offset(w * 0.50f + tugShift, cliffY - 6f)

    if (phase != DuelRoundPhase.CRASHED) {
        drawLine(
            color = Color(0xFFD7B882),
            start = leftAnchor,
            end = sackTop,
            strokeWidth = 5.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFD7B882),
            start = sackTop,
            end = rightAnchor,
            strokeWidth = 5.5f,
            cap = StrokeCap.Round
        )
    } else {
        // Snapped rope halves!
        drawLine(
            color = Color(0xFFD7B882),
            start = leftAnchor,
            end = Offset(w * 0.41f, cliffY + 28f),
            strokeWidth = 5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 6f)),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFD7B882),
            start = rightAnchor,
            end = Offset(w * 0.59f, cliffY + 28f),
            strokeWidth = 5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 6f)),
            cap = StrokeCap.Round
        )
    }

    // Center Dollar Sack overflowing with gold
    val sackDrop = if (phase == DuelRoundPhase.CRASHED) 46f else 0f
    val sackCenter = Offset(sackTop.x, sackTop.y + 38f + sackDrop)
    drawOval(
        color = Color(0xFFE5DFD3),
        topLeft = Offset(sackCenter.x - 42f, sackCenter.y - 36f),
        size = Size(84f, 84f)
    )
    drawOval(
        color = Color(0xFF9C8E78),
        topLeft = Offset(sackCenter.x - 42f, sackCenter.y - 36f),
        size = Size(84f, 84f),
        style = Stroke(width = 3.5f, join = StrokeJoin.Round)
    )
    // Gold bullion peeking out top of sack
    drawRoundRect(
        color = Color(0xFFFFD54F),
        topLeft = Offset(sackCenter.x - 24f, sackCenter.y - 44f),
        size = Size(48f, 16f)
    )
    // Dollar circle stamp on sack
    drawCircle(
        color = Color(0xFF8C7B63),
        radius = 14f,
        center = Offset(sackCenter.x, sackCenter.y + 8f),
        style = Stroke(width = 3f)
    )

    // Left 3 Sheriff Cowboys (Blue Bandanas)
    val sheriffAlpha = if (sheriffAlive) 1f else 0.35f
    listOf(0.14f, 0.22f, 0.30f).forEachIndexed { idx, xFrac ->
        drawCowboySilhouette(
            base = Offset(w * xFrac + tugShift * 0.4f, cliffY - 2f),
            bandanaColor = SheriffBlue.copy(alpha = sheriffAlpha),
            leanLeft = true,
            scale = 1.0f - idx * 0.04f,
            alpha = sheriffAlpha
        )
    }

    // Right 3 Outlaw Bandits (Crimson Bandanas)
    val banditAlpha = if (banditAlive) 1f else 0.35f
    listOf(0.70f, 0.78f, 0.86f).forEachIndexed { idx, xFrac ->
        drawCowboySilhouette(
            base = Offset(w * xFrac + tugShift * 0.4f, cliffY - 2f),
            bandanaColor = BanditCrimson.copy(alpha = banditAlpha),
            leanLeft = false,
            scale = 1.0f - idx * 0.04f,
            alpha = banditAlpha
        )
    }
}

private fun DrawScope.drawCowboySilhouette(
    base: Offset,
    bandanaColor: Color,
    leanLeft: Boolean,
    scale: Float,
    alpha: Float
) {
    val dir = if (leanLeft) -1f else 1f
    val bodyColor = Color(0xFF3E3834).copy(alpha = alpha)
    val hatColor = Color(0xFF2B221D).copy(alpha = alpha)

    // Legs braced
    drawLine(bodyColor, base, Offset(base.x + dir * 12f * scale, base.y - 26f * scale), strokeWidth = 7f * scale, cap = StrokeCap.Round)
    drawLine(bodyColor, Offset(base.x - dir * 10f * scale, base.y), Offset(base.x + dir * 10f * scale, base.y - 26f * scale), strokeWidth = 7f * scale, cap = StrokeCap.Round)
    // Torso leaning back pulling rope
    val shoulder = Offset(base.x + dir * 20f * scale, base.y - 50f * scale)
    drawLine(bodyColor, Offset(base.x + dir * 11f * scale, base.y - 26f * scale), shoulder, strokeWidth = 12f * scale, cap = StrokeCap.Round)
    // Bandana scarf
    drawCircle(bandanaColor, radius = 6.5f * scale, center = Offset(shoulder.x, shoulder.y - 4f * scale))
    // Head & Cowboy Hat
    val head = Offset(shoulder.x + dir * 3f * scale, shoulder.y - 12f * scale)
    drawCircle(Color(0xFF7D5A47).copy(alpha = alpha), radius = 7.5f * scale, center = head)
    drawLine(hatColor, Offset(head.x - 14f * scale, head.y - 4f * scale), Offset(head.x + 14f * scale, head.y - 4f * scale), strokeWidth = 4f * scale, cap = StrokeCap.Round)
    drawRoundRect(hatColor, topLeft = Offset(head.x - 8f * scale, head.y - 12f * scale), size = Size(16f * scale, 8f * scale))
}
