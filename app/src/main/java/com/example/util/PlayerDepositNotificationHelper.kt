package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.PaymentRingtoneEvent
import java.util.Locale

object PlayerDepositNotificationHelper {

    const val CHANNEL_DEPOSIT_APPROVED_ID = "player_deposit_approved_v1"
    const val EXTRA_OPEN_WALLET_HISTORY = "extra_open_wallet_history"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_DEPOSIT_APPROVED_ID) != null) return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL_DEPOSIT_APPROVED_ID,
            "Deposit & Wallet Approvals",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when your Add Money / QR deposit is approved and credited to your wallet."
            enableLights(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 250L, 120L, 250L)
            setSound(soundUri, audioAttrs)
        }
        runCatching { nm.createNotificationChannel(channel) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showDepositApprovedNotification(context: Context, event: PaymentRingtoneEvent) {
        val appCtx = context.applicationContext ?: context
        if (!hasNotificationPermission(appCtx)) {
            Log.d("PlayerDepositNotif", "Skipping system notification: POST_NOTIFICATIONS not granted yet")
            return
        }
        ensureChannel(appCtx)
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val amountStr = String.format(Locale.US, "%.2f", event.amount)
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_WALLET_HISTORY, true)
        }
        val notifId = 41000 + (event.txnId.hashCode() and 0x7FFF)
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "✅ ₹$amountStr Add Money Approved!"
        val shortText = "Aapke wallet me ₹$amountStr credit ho gaya hai (${event.txnId})."
        val bigText = "Congratulations ${event.userName}! Aapka ₹$amountStr deposit (${event.txnId}) Admin ne APPROVE kar diya hai aur Game Wallet me add ho gaya hai."

        val notif = NotificationCompat.Builder(appCtx, CHANNEL_DEPOSIT_APPROVED_ID)
            .setSmallIcon(R.drawable.ic_club51_icon_fg)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching { nm.notify(notifId, notif) }
            .onFailure { Log.w("PlayerDepositNotif", "Failed to post system notification: ${it.message}") }
    }
}
