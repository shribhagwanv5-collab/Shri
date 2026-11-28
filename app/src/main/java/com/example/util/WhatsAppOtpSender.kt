package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class WhatsAppDispatchResult(
    val success: Boolean,
    val mode: String, // "SENT_API", "WHATSAPP_APP_READY", "FAILED"
    val message: String
)

object WhatsAppOtpSender {

    private val secureRandom = SecureRandom()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun generateOtp(): String {
        return (secureRandom.nextInt(9000) + 1000).toString()
    }

    fun isValidIndianMobile(mobile: String): Boolean {
        val digits = mobile.filter { it.isDigit() }
        return digits.length == 10
    }

    fun normalizePhoneWithCountryCode(mobile: String): String {
        val digits = mobile.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun formatOtpMessage(
        otp: String,
        mobile: String,
        purpose: String,
        playerName: String = ""
    ): String {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        val purposeTitle = if (purpose.uppercase().contains("SIGNUP")) "New Account Sign Up" else "Account Login"
        return buildString {
            appendLine("🔐 *ANGPT MINING - WhatsApp OTP*")
            appendLine()
            if (playerName.isNotBlank()) {
                appendLine("Namaste *$playerName*,")
            }
            appendLine("Aapka *$purposeTitle* OTP code hai:")
            appendLine()
            appendLine("👉 OTP: *$otp*")
            appendLine("📱 Mobile: +91 $cleanMobile")
            appendLine("⏱️ Valid for: 5 minutes")
            appendLine()
            append("Security Warning: Yeh OTP kisi ke saath share na karein.")
        }
    }

    /**
     * Opens WhatsApp (or WhatsApp Business / browser chooser) with the OTP message pre-filled for recipientMobile.
     */
    fun openWhatsAppWithOtp(
        context: Context,
        recipientMobile: String,
        message: String
    ): Boolean {
        val intlPhone = normalizePhoneWithCountryCode(recipientMobile)
        if (intlPhone.length < 10) return false
        val encodedText = Uri.encode(message)
        val url = "https://api.whatsapp.com/send?phone=$intlPhone&text=$encodedText"
        val baseIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // Try standard WhatsApp first, then WhatsApp Business, then system chooser
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                val targeted = Intent(baseIntent).setPackage(pkg)
                context.startActivity(targeted)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try next package
            } catch (_: Exception) {
                // Try next package
            }
        }

        return try {
            context.startActivity(baseIntent)
            true
        } catch (e: Exception) {
            Log.e("WhatsAppOtpSender", "Unable to open WhatsApp: ${e.message}")
            false
        }
    }

    /**
     * Routes Real WhatsApp OTP requests through the configured Secure Backend Proxy URL.
     * Server handles OTP generation, storage, and Meta Cloud API / Gateway delivery.
     */
    suspend fun sendOtpViaApi(
        config: AdminConfig,
        recipientMobile: String,
        purpose: String,
        playerName: String = ""
    ): WhatsAppDispatchResult = withContext(Dispatchers.IO) {
        val cleanDigits = recipientMobile.filter { it.isDigit() }.takeLast(10)
        if (cleanDigits.length != 10) {
            return@withContext WhatsAppDispatchResult(
                success = false,
                mode = "FAILED",
                message = "Valid 10-digit WhatsApp number dalein"
            )
        }

        val proxyUrl = config.otpBackendProxyUrl.trim()
        if (!proxyUrl.startsWith("http://") && !proxyUrl.startsWith("https://")) {
            return@withContext WhatsAppDispatchResult(
                success = false,
                mode = "NO_API_CONFIGURED",
                message = "Secure Backend OTP Proxy URL Admin Panel me set nahi hai."
            )
        }

        val res = SecureOtpProxyClient.sendOtpViaProxy(
            proxyBaseUrl = proxyUrl,
            channel = "WHATSAPP",
            recipient = cleanDigits,
            purpose = purpose,
            playerName = playerName
        )
        WhatsAppDispatchResult(
            success = res.success,
            mode = if (res.success) "SENT_API" else res.mode,
            message = res.message
        )
    }
}
