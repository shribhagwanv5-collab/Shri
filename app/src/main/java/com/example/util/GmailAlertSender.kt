package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.model.AdminConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class EmailDispatchResult(
    val success: Boolean,
    val mode: String, // "SENT_AUTO", "GMAIL_APP_READY", "FAILED"
    val message: String
)

object GmailAlertSender {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addNetworkInterceptor { chain ->
                if (!SecurityCryptoHelper.isSafeHttpsUrl(chain.request().url.toString())) {
                    throw SecurityException("Blocked unsafe webhook URL")
                }
                chain.proceed(chain.request())
            }
            .build()
    }

    fun isValidEmail(email: String): Boolean {
        val clean = email.trim()
        return clean.isNotBlank() && EMAIL_REGEX.matches(clean)
    }

    fun formatTransactionSubject(
        type: String,
        statusLabel: String,
        amount: Double,
        txnId: String
    ): String {
        val emoji = if (type.uppercase().contains("WITHDRAW")) "🏦" else "💰"
        val cleanType = if (type.uppercase().contains("WITHDRAW")) "Withdrawal" else "Deposit"
        return "$emoji $cleanType $statusLabel: ₹${String.format(Locale.US, "%.2f", amount)} ($txnId) - 51CLUB"
    }

    fun formatTransactionBody(
        txnId: String,
        type: String,
        statusLabel: String,
        playerName: String,
        playerId: String,
        playerMobile: String,
        playerGmail: String,
        amount: Double,
        paymentMethod: String,
        utrOrDetails: String,
        timestamp: Long
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(timestamp))
        val isWithdraw = type.uppercase().contains("WITHDRAW")
        val typeTitle = if (isWithdraw) "WITHDRAWAL (निकासी)" else "DEPOSIT (जमा)"
        return buildString {
            appendLine("=====================================")
            appendLine("          51CLUB - GMAIL ALERT         ")
            appendLine("=====================================")
            appendLine()
            appendLine("Transaction Type : $typeTitle")
            appendLine("Status           : $statusLabel")
            appendLine("Transaction ID   : $txnId")
            appendLine("Amount           : ₹${String.format(Locale.US, "%.2f", amount)}")
            appendLine("Date & Time      : $dateStr")
            appendLine()
            appendLine("--- Player Details ---")
            appendLine("Player Name      : $playerName")
            if (playerId.isNotBlank()) appendLine("Game ID          : $playerId")
            appendLine("Mobile Number    : +91 $playerMobile")
            if (playerGmail.isNotBlank()) appendLine("Player Gmail     : $playerGmail")
            appendLine()
            appendLine("--- Payment Details ---")
            appendLine("Method / Dest    : $paymentMethod")
            if (utrOrDetails.isNotBlank()) appendLine("UTR / Account    : $utrOrDetails")
            appendLine()
            appendLine("Thank you for playing on 51CLUB!")
        }
    }

    fun formatDirectPlayerMessageBody(
        playerName: String,
        playerMobile: String,
        message: String,
        senderEmail: String = "techboy8416@gmail.com",
        timestamp: Long = System.currentTimeMillis()
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(timestamp))
        return buildString {
            appendLine("=====================================")
            appendLine("      51CLUB - OFFICIAL MESSAGE      ")
            appendLine("=====================================")
            appendLine()
            if (playerName.isNotBlank()) {
                appendLine("Namaste $playerName,")
                appendLine()
            }
            appendLine(message.trim())
            appendLine()
            appendLine("-------------------------------------")
            appendLine("From         : $senderEmail")
            if (playerMobile.isNotBlank()) appendLine("Player Mobile: +91 $playerMobile")
            appendLine("Sent At      : $dateStr")
            appendLine("51CLUB Support Team")
        }
    }

    fun formatOtpSubject(purpose: String): String {
        val upper = purpose.uppercase()
        val purposeTitle = when {
            upper.contains("SIGNUP") -> "New Account Sign Up"
            upper.contains("FORGOT") || upper.contains("RESET") -> "Password Reset"
            upper.contains("TEST") -> "Admin OTP Test"
            else -> "Account Login"
        }
        return "🔐 Real OTP Code for $purposeTitle - 51CLUB"
    }

    fun formatOtpEmailBody(
        otp: String,
        recipientGmail: String,
        purpose: String,
        playerName: String = "",
        expiryMinutes: Int = 5
    ): String {
        val upper = purpose.uppercase()
        val purposeTitle = when {
            upper.contains("SIGNUP") -> "New Account Sign Up"
            upper.contains("FORGOT") || upper.contains("RESET") -> "Password Reset"
            upper.contains("TEST") -> "Admin OTP Verification Test"
            else -> "Account Login"
        }
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date())
        return buildString {
            appendLine("=====================================")
            appendLine("           51CLUB - GMAIL OTP          ")
            appendLine("=====================================")
            appendLine()
            if (playerName.isNotBlank()) {
                appendLine("Namaste $playerName,")
                appendLine()
            }
            appendLine("Aapke $purposeTitle verification ke liye Real OTP code neeche diya gaya hai:")
            appendLine()
            appendLine("    >>>  OTP CODE : $otp  <<<")
            appendLine()
            appendLine("Gmail ID   : $recipientGmail")
            appendLine("Valid For  : $expiryMinutes Minutes")
            appendLine("Requested  : $dateStr")
            appendLine()
            appendLine("Security Notice: Yeh OTP kisi ke saath share na karein.")
            appendLine("51CLUB Support Team")
        }
    }

    /**
     * Opens the Gmail Android app (or fallback email client) pre-filled with recipient(s), subject & receipt body.
     */
    fun openGmailAppCompose(
        context: Context,
        recipients: List<String>,
        subject: String,
        body: String
    ): Boolean {
        val validRecipients = recipients.map { it.trim() }.filter { isValidEmail(it) }.distinct()
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (validRecipients.isNotEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, validRecipients.toTypedArray())
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            val gmailIntent = Intent(intent).apply {
                setPackage("com.google.android.gm")
            }
            context.startActivity(gmailIntent)
            true
        } catch (_: ActivityNotFoundException) {
            try {
                val chooser = Intent.createChooser(intent, "Send Alert via Gmail").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            } catch (e: Exception) {
                Log.e("GmailAlertSender", "No email client available: ${e.message}")
                false
            }
        } catch (e: Exception) {
            Log.e("GmailAlertSender", "Failed to launch Gmail: ${e.message}")
            false
        }
    }

    /**
     * Sends an actual email securely via the configured Backend OTP/Gmail Proxy (or Apps Script Webhook),
     * keeping all Gmail credentials safely on the server.
     */
    suspend fun sendSilentEmail(
        config: AdminConfig,
        recipients: List<String>,
        subject: String,
        body: String,
        metadata: Map<String, Any> = emptyMap()
    ): EmailDispatchResult = withContext(Dispatchers.IO) {
        val validRecipients = recipients.map { it.trim() }.filter { isValidEmail(it) }.distinct()
        if (validRecipients.isEmpty()) {
            return@withContext EmailDispatchResult(
                success = false,
                mode = "FAILED",
                message = "No valid recipient Gmail configured"
            )
        }

        val proxyUrl = config.otpBackendProxyUrl.trim()
        if (SecurityCryptoHelper.isSafeHttpsUrl(proxyUrl)) {
            return@withContext SecureOtpProxyClient.sendGmailAlertViaProxy(proxyUrl, validRecipients, subject, body, metadata)
        }

        val webhookUrl = config.gmailWebhookUrl.trim()
        if (SecurityCryptoHelper.isSafeHttpsUrl(webhookUrl)) {
            return@withContext sendViaWebhook(webhookUrl, validRecipients, subject, body, metadata)
        }

        EmailDispatchResult(
            success = false,
            mode = "GMAIL_APP_READY",
            message = "Admin Panel me Secure HTTPS Backend Proxy URL set karein ya 'Gmail Par Bhejein' dabayein"
        )
    }

    private fun sendViaWebhook(
        webhookUrl: String,
        recipients: List<String>,
        subject: String,
        body: String,
        metadata: Map<String, Any>
    ): EmailDispatchResult {
        return try {
            val senderEmail = (metadata["senderEmail"] as? String)
                ?.trim()?.takeIf { isValidEmail(it) }
                ?: (metadata["from"] as? String)?.trim()?.takeIf { isValidEmail(it) }
                ?: configFallbackSender(metadata)
            val json = JSONObject().apply {
                put("action", "sendAlert")
                put("from", senderEmail)
                put("senderEmail", senderEmail)
                put("replyTo", senderEmail)
                put("to", recipients.joinToString(","))
                put("recipients", JSONArray(recipients))
                put("subject", subject)
                put("body", body)
                metadata.forEach { (k, v) -> put(k, v) }
            }
            val reqBody = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(webhookUrl)
                .post(reqBody)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    EmailDispatchResult(true, "SENT_AUTO", "Sent via Backend Webhook to ${recipients.joinToString(", ")}")
                } else {
                    EmailDispatchResult(false, "FAILED", "Webhook HTTP ${resp.code}: ${resp.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("GmailAlertSender", "Webhook email error: ${e.message}")
            EmailDispatchResult(false, "FAILED", "Webhook error: ${e.localizedMessage ?: "Network failure"}")
        }
    }

    private fun configFallbackSender(metadata: Map<String, Any>): String {
        val raw = (metadata["replyTo"] as? String)?.trim().orEmpty()
        return if (isValidEmail(raw)) raw else "techboy8416@gmail.com"
    }

    const val GOOGLE_APPS_SCRIPT_TEMPLATE = SecureOtpProxyClient.APPS_SCRIPT_SECURE_OTP_PROXY
}
