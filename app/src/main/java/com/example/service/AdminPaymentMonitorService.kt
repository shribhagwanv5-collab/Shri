package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MasterAdminActivity
import com.example.R
import com.example.data.GameRepository
import com.example.model.PaymentRingtoneEvent
import com.example.model.PlayerGameAlertEvent
import com.example.util.PaymentRingtonePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AdminPaymentMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectEventsJob: Job? = null
    private var dismissSyncJob: Job? = null
    private var collectGameAlertsJob: Job? = null
    private var dismissGameAlertSyncJob: Job? = null
    private var pollJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_RINGTONE) {
            PaymentRingtonePlayer.stop()
            runCatching {
                val repo = GameRepository.getInstance(applicationContext)
                repo.dismissLatestPaymentAlert()
                repo.dismissLatestPlayerGameAlert()
            }
            cancelPaymentAlertNotification()
            cancelPlayerGameAlertNotification()
            return START_STICKY
        }

        ensureNotificationChannels()
        val monitorNotification = buildMonitorNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, MONITOR_NOTIFICATION_ID, monitorNotification, fgsType)
        }
        _isRunning.value = true

        val repository = GameRepository.getInstance(applicationContext)
        repository.setAdminMonitorMode(true)
        PaymentRingtonePlayer.refreshConfig(applicationContext)
        startMonitoringLoops(repository)

        return START_STICKY
    }

    private fun startMonitoringLoops(repository: GameRepository) {
        if (collectEventsJob == null || collectEventsJob?.isActive != true) {
            collectEventsJob = serviceScope.launch {
                repository.paymentRingtoneEvents.collect { event ->
                    PaymentRingtonePlayer.playPaymentRingtone(
                        context = applicationContext,
                        eventId = event.eventId
                    )
                    showIncomingPaymentNotification(event)
                }
            }
        }

        if (dismissSyncJob == null || dismissSyncJob?.isActive != true) {
            dismissSyncJob = serviceScope.launch {
                repository.latestPaymentAlert.collect { activeAlert ->
                    if (activeAlert == null) {
                        cancelPaymentAlertNotification()
                    }
                }
            }
        }

        if (collectGameAlertsJob == null || collectGameAlertsJob?.isActive != true) {
            collectGameAlertsJob = serviceScope.launch {
                repository.playerGameAlertEvents.collect { event ->
                    val cfg = PaymentRingtonePlayer.refreshConfig(applicationContext)
                    if (cfg.gameEntryAlertEnabled) {
                        PaymentRingtonePlayer.playPlayerGameAlertRingtone(
                            context = applicationContext,
                            eventId = event.eventId
                        )
                        showIncomingPlayerGameNotification(event)
                    }
                }
            }
        }

        if (dismissGameAlertSyncJob == null || dismissGameAlertSyncJob?.isActive != true) {
            dismissGameAlertSyncJob = serviceScope.launch {
                repository.latestPlayerGameAlert.collect { activeAlert ->
                    if (activeAlert == null) {
                        cancelPlayerGameAlertNotification()
                    }
                }
            }
        }

        if (pollJob == null || pollJob?.isActive != true) {
            pollJob = serviceScope.launch(Dispatchers.IO) {
                while (isActive) {
                    runCatching { repository.refreshPendingDepositsFromServer() }
                    delay(POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR_ID,
            "51CLUB Admin Background Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps QR payment listener active so ringtone plays even when Admin app is closed or minimized."
            setSound(null, null)
            enableVibration(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_PAYMENT_ALERT_ID,
            "QR Payment Received Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant heads-up alert when a new QR/UPI payment arrives."
            // Sound is played by PaymentRingtonePlayer (selected song / phone ringtone)
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 180, 350)
        }

        val gameAlertChannel = NotificationChannel(
            CHANNEL_PLAYER_GAME_ALERT_ID,
            "Player Game Entry & Live Bet Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant heads-up notification & ringtone when a player enters a game or places a bet."
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300)
        }

        nm.createNotificationChannel(monitorChannel)
        nm.createNotificationChannel(alertChannel)
        nm.createNotificationChannel(gameAlertChannel)
    }

    private fun buildOpenAdminPendingIntent(): PendingIntent {
        val openIntent = Intent(this, MasterAdminActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildStopRingtonePendingIntent(): PendingIntent {
        val stopIntent = Intent(this, AdminPaymentMonitorService::class.java).apply {
            action = ACTION_STOP_RINGTONE
        }
        return PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildMonitorNotification(): Notification {
        val songName = PaymentRingtonePlayer.config.value.customDisplayName
        return NotificationCompat.Builder(this, CHANNEL_MONITOR_ID)
            .setSmallIcon(R.drawable.ic_club51_icon_fg)
            .setContentTitle("51CLUB Admin Live • Monitor ON")
            .setContentText("QR / Add Money payment aate hi '$songName' bajega")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(buildOpenAdminPendingIntent())
            .build()
    }

    private fun showIncomingPaymentNotification(event: PaymentRingtoneEvent) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notif = NotificationCompat.Builder(this, CHANNEL_PAYMENT_ALERT_ID)
            .setSmallIcon(R.drawable.ic_club51_icon_fg)
            .setContentTitle("🔔 QR Payment Received • ₹${String.format("%.2f", event.amount)}")
            .setContentText("${event.userName} (+91 ${event.userMobile}) • Approval Pending")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Player ${event.userName} (+91 ${event.userMobile}) ne ₹${String.format("%.2f", event.amount)} ki QR payment bheji hai. Open Admin Panel to verify & approve."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSound(null)
            .setVibrate(longArrayOf(0, 350, 180, 350))
            .setContentIntent(buildOpenAdminPendingIntent())
            .addAction(0, "STOP RINGTONE", buildStopRingtonePendingIntent())
            .build()

        runCatching { nm.notify(PAYMENT_ALERT_NOTIFICATION_ID, notif) }
    }

    private fun cancelPaymentAlertNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.cancel(PAYMENT_ALERT_NOTIFICATION_ID) }
    }

    private fun showIncomingPlayerGameNotification(event: PlayerGameAlertEvent) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isBet = event.alertType == "PLACED_BET"
        val title = if (isBet) {
            "💰 Live Bet ₹${event.amount.toInt()} • ${event.gameName}"
        } else {
            "🎮 Player Game Khelne Aaya! • ${event.gameName}"
        }
        val body = "${event.userName} (${event.userId}) • +91 ${event.userMobile} • Wallet ₹${String.format("%.0f", event.walletMrp)}"
        val bigBody = if (isBet) {
            "Player ${event.userName} (${event.userId}, +91 ${event.userMobile}) ne ${event.gameName} me ₹${event.amount.toInt()} ka dav lagaya hai. Wallet: ₹${String.format("%.0f", event.walletMrp)}."
        } else {
            "Player ${event.userName} (${event.userId}, +91 ${event.userMobile}) abhi ${event.gameName} khelne aaya hai! Wallet: ₹${String.format("%.0f", event.walletMrp)}."
        }
        val notif = NotificationCompat.Builder(this, CHANNEL_PLAYER_GAME_ALERT_ID)
            .setSmallIcon(R.drawable.ic_club51_icon_fg)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSound(null)
            .setVibrate(longArrayOf(0, 300, 150, 300))
            .setContentIntent(buildOpenAdminPendingIntent())
            .addAction(0, "STOP RINGTONE", buildStopRingtonePendingIntent())
            .build()

        runCatching { nm.notify(GAME_ALERT_NOTIFICATION_ID, notif) }
    }

    private fun cancelPlayerGameAlertNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.cancel(GAME_ALERT_NOTIFICATION_ID) }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep foreground monitoring running even if Admin swipes task from recents
        startIfAdminApp(applicationContext)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_MONITOR = "com.example.action.START_ADMIN_QR_MONITOR"
        const val ACTION_STOP_RINGTONE = "com.example.action.STOP_ADMIN_QR_RINGTONE"

        private const val CHANNEL_MONITOR_ID = "admin_qr_monitor_live"
        private const val CHANNEL_PAYMENT_ALERT_ID = "admin_qr_payment_alert"
        private const val CHANNEL_PLAYER_GAME_ALERT_ID = "admin_player_game_alert"
        private const val MONITOR_NOTIFICATION_ID = 5101
        private const val PAYMENT_ALERT_NOTIFICATION_ID = 5102
        private const val GAME_ALERT_NOTIFICATION_ID = 5103
        private const val POLL_INTERVAL_MS = 8_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startIfAdminApp(context: Context) {
            if (!BuildConfig.APPLICATION_ID.contains("admin", ignoreCase = true)) return
            val appCtx = context.applicationContext ?: context
            val intent = Intent(appCtx, AdminPaymentMonitorService::class.java).apply {
                action = ACTION_START_MONITOR
            }
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }
        }
    }
}
