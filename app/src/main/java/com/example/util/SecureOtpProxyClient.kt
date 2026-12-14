package com.example.util

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProxyOtpResult(
    val success: Boolean,
    val mode: String, // "SENT_PROXY", "NO_BACKEND_URL", "FAILED"
    val message: String
)

/**
 * Client for communicating with the secure backend OTP proxy (Cloud Run / Node.js / Firebase Functions / Google Apps Script).
 * Keeps all third-party WhatsApp API tokens and Gmail SMTP passwords strictly on the server—never in the Android APK.
 */
object SecureOtpProxyClient {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(true)
            .addNetworkInterceptor { chain ->
                val reqUrl = chain.request().url.toString()
                if (!SecurityCryptoHelper.isSafeHttpsUrl(reqUrl)) {
                    throw SecurityException("Blocked unsafe non-HTTPS or private network target")
                }
                chain.proceed(chain.request())
            }
            .build()
    }

    private fun resolveEndpoint(proxyBaseUrl: String, pathSuffix: String): String {
        val clean = proxyBaseUrl.trim().trimEnd('/')
        if (clean.contains("script.google.com", ignoreCase = true) || clean.endsWith(".exec")) {
            return clean
        }
        return "$clean$pathSuffix"
    }

    suspend fun sendOtpViaProxy(
        proxyBaseUrl: String,
        channel: String, // "WHATSAPP" | "GMAIL"
        recipient: String,
        purpose: String, // "LOGIN" | "SIGNUP" | "TEST"
        playerName: String = "",
        otpDigits: Int = 4
    ): ProxyOtpResult = withContext(Dispatchers.IO) {
        val base = proxyBaseUrl.trim()
        if (!SecurityCryptoHelper.isSafeHttpsUrl(base)) {
            return@withContext ProxyOtpResult(
                success = false,
                mode = "NO_BACKEND_URL",
                message = "Secure HTTPS OTP Backend URL abhi Admin Panel me set nahi hai."
            )
        }

        val cleanDigits = if (otpDigits == 6) 6 else 4
        val url = resolveEndpoint(base, "/otp/send")
        val payload = JSONObject().apply {
            put("action", "sendOtp")
            put("channel", channel.uppercase())
            put("recipient", recipient.trim())
            put("purpose", purpose.uppercase())
            put("playerName", playerName.trim())
            put("otpDigits", cleanDigits)
        }

        try {
            val reqBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(url)
                .post(reqBody)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                val json = try {
                    JSONObject(rawBody)
                } catch (_: Exception) {
                    null
                }
                val ok = resp.isSuccessful && (json?.optBoolean("success", true) ?: true)
                val serverMsg = json?.optString("message").orEmpty()
                if (ok) {
                    ProxyOtpResult(
                        success = true,
                        mode = "SENT_PROXY",
                        message = serverMsg.ifBlank {
                            if (channel.uppercase() == "GMAIL") {
                                "✅ Real OTP aapki Gmail ($recipient) par bhej diya gaya hai! Inbox / Spam check karein."
                            } else {
                                "✅ Real OTP aapke WhatsApp ($recipient) par bhej diya gaya hai! WhatsApp check karein."
                            }
                        }
                    )
                } else {
                    ProxyOtpResult(
                        success = false,
                        mode = "FAILED",
                        message = serverMsg.ifBlank { "Backend HTTP ${resp.code}: ${resp.message}" }
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("SecureOtpProxy", "sendOtp error: ${e.message}")
            ProxyOtpResult(
                success = false,
                mode = "FAILED",
                message = "Backend network error: ${e.localizedMessage ?: "Connection failed"}"
            )
        }
    }

    suspend fun verifyOtpViaProxy(
        proxyBaseUrl: String,
        channel: String, // "WHATSAPP" | "GMAIL"
        recipient: String,
        purpose: String, // "LOGIN" | "SIGNUP"
        otp: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val base = proxyBaseUrl.trim()
        if (!SecurityCryptoHelper.isSafeHttpsUrl(base)) {
            return@withContext Result.failure(Exception("Secure HTTPS OTP Backend URL Admin Panel me set nahi hai."))
        }

        val url = resolveEndpoint(base, "/otp/verify")
        val payload = JSONObject().apply {
            put("action", "verifyOtp")
            put("channel", channel.uppercase())
            put("recipient", recipient.trim())
            put("purpose", purpose.uppercase())
            put("otp", otp.trim())
        }

        try {
            val reqBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(url)
                .post(reqBody)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                val json = try {
                    JSONObject(rawBody)
                } catch (_: Exception) {
                    null
                }
                val verified = resp.isSuccessful && (json?.optBoolean("verified", false) == true || json?.optBoolean("success", false) == true)
                if (verified) {
                    Result.success(Unit)
                } else {
                    val errMsg = json?.optString("message").orEmpty()
                        .ifBlank { "Galat ya expire OTP! Kripya sahi OTP dalein." }
                    Result.failure(Exception(errMsg))
                }
            }
        } catch (e: Exception) {
            Log.e("SecureOtpProxy", "verifyOtp error: ${e.message}")
            Result.failure(Exception("OTP verify network error: ${e.localizedMessage ?: "Try again"}"))
        }
    }

    suspend fun sendGmailAlertViaProxy(
        proxyBaseUrl: String,
        recipients: List<String>,
        subject: String,
        body: String,
        metadata: Map<String, Any> = emptyMap()
    ): EmailDispatchResult = withContext(Dispatchers.IO) {
        val base = proxyBaseUrl.trim()
        if (!SecurityCryptoHelper.isSafeHttpsUrl(base)) {
            return@withContext EmailDispatchResult(
                success = false,
                mode = "GMAIL_APP_READY",
                message = "Admin Panel me Secure HTTPS Backend Proxy URL set karein ya Gmail App se bhejein."
            )
        }

        val url = resolveEndpoint(base, "/alert/gmail")
        val payload = JSONObject().apply {
            put("action", "sendAlert")
            put("to", recipients.joinToString(","))
            put("subject", subject)
            put("body", body)
            metadata.forEach { (k, v) -> put(k, v) }
        }

        try {
            val reqBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(url)
                .post(reqBody)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                val json = try {
                    JSONObject(rawBody)
                } catch (_: Exception) {
                    null
                }
                val ok = resp.isSuccessful && (json?.optBoolean("success", true) ?: true)
                if (ok) {
                    EmailDispatchResult(
                        success = true,
                        mode = "SENT_AUTO",
                        message = "Sent via Secure Backend to ${recipients.joinToString(", ")}"
                    )
                } else {
                    EmailDispatchResult(
                        success = false,
                        mode = "FAILED",
                        message = json?.optString("message")?.ifBlank { null }
                            ?: "Backend HTTP ${resp.code}: ${resp.message}"
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("SecureOtpProxy", "sendAlert error: ${e.message}")
            EmailDispatchResult(
                success = false,
                mode = "FAILED",
                message = "Backend alert error: ${e.localizedMessage ?: "Network failure"}"
            )
        }
    }

    const val APPS_SCRIPT_SECURE_OTP_PROXY = """// Google Apps Script Secure OTP & Gmail Backend Proxy (100% Free)
// Secrets stay safely inside Project Settings -> Script Properties (NEVER in APK!)
function doPost(e) {
  var data = JSON.parse(e.postData.contents || '{}');
  var action = data.action || 'sendAlert';
  var cache = CacheService.getScriptCache();
  var props = PropertiesService.getScriptProperties();

  if (action === 'sendOtp') {
    var channel = (data.channel || 'GMAIL').toUpperCase();
    var recipient = String(data.recipient || '').trim().toLowerCase();
    var purpose = (data.purpose || 'LOGIN').toUpperCase();
    var digits = Number(data.otpDigits) === 6 ? 6 : 4;
    var otp = digits === 6
      ? String(Math.floor(100000 + Math.random() * 900000))
      : String(Math.floor(1000 + Math.random() * 9000));
    var key = 'otp:' + channel + ':' + recipient + ':' + purpose;
    cache.put(key, otp, 300); // 5 minutes expiry

    if (channel === 'GMAIL') {
      MailApp.sendEmail({
        to: recipient,
        subject: '🔐 Real OTP Code - 51CLUB',
        body: 'Aapka ' + purpose + ' Real OTP code hai: ' + otp + '\n\nYeh OTP 5 minute ke liye valid hai.'
      });
      return jsonOut({ success: true, message: '✅ Real OTP aapki Gmail par bhej diya gaya hai!' });
    }

    if (channel === 'WHATSAPP') {
      var phone = recipient.replace(/\D/g, '').slice(-10);
      var intl = '91' + phone;
      var msg = '🔐 51CLUB\nAapka ' + purpose + ' OTP: *' + otp + '*\nValid: 5 minutes.';
      var waToken = props.getProperty('WHATSAPP_CLOUD_ACCESS_TOKEN');
      var waPhoneId = props.getProperty('WHATSAPP_CLOUD_PHONE_NUMBER_ID');
      var waWebhook = props.getProperty('WHATSAPP_GATEWAY_WEBHOOK_URL');

      if (waToken && waPhoneId) {
        UrlFetchApp.fetch('https://graph.facebook.com/v19.0/' + waPhoneId + '/messages', {
          method: 'post',
          contentType: 'application/json',
          headers: { Authorization: 'Bearer ' + waToken },
          payload: JSON.stringify({
            messaging_product: 'whatsapp',
            to: intl,
            type: 'text',
            text: { body: msg }
          })
        });
        return jsonOut({ success: true, message: '✅ Real OTP aapke WhatsApp par bhej diya gaya hai!' });
      } else if (waWebhook) {
        if (waWebhook.indexOf('{otp}') !== -1) {
          var getUrl = waWebhook.replace('{phone}', encodeURIComponent(intl))
            .replace('{mobile}', encodeURIComponent(phone))
            .replace('{otp}', encodeURIComponent(otp))
            .replace('{message}', encodeURIComponent(msg));
          UrlFetchApp.fetch(getUrl);
        } else {
          UrlFetchApp.fetch(waWebhook, {
            method: 'post',
            contentType: 'application/json',
            payload: JSON.stringify({ phone: intl, to: intl, mobile: phone, otp: otp, message: msg })
          });
        }
        return jsonOut({ success: true, message: '✅ Real OTP aapke WhatsApp par bhej diya gaya hai!' });
      }
      return jsonOut({ success: false, message: 'Apps Script Properties me WHATSAPP_CLOUD_ACCESS_TOKEN ya WHATSAPP_GATEWAY_WEBHOOK_URL set karein.' });
    }
  }

  if (action === 'verifyOtp') {
    var ch = (data.channel || 'GMAIL').toUpperCase();
    var rcpt = String(data.recipient || '').trim().toLowerCase();
    var purp = (data.purpose || 'LOGIN').toUpperCase();
    var entered = String(data.otp || '').trim();
    var k = 'otp:' + ch + ':' + rcpt + ':' + purp;
    var expected = cache.get(k);
    if (!expected) {
      return jsonOut({ verified: false, success: false, message: 'OTP expire ho gaya hai ya generate nahi hua.' });
    }
    if (entered !== expected) {
      return jsonOut({ verified: false, success: false, message: 'Galat OTP! Kripya sahi 4-digit OTP dalein.' });
    }
    cache.remove(k);
    return jsonOut({ verified: true, success: true, message: 'OTP verified!' });
  }

  // Deposit & Withdrawal Gmail Alert
  MailApp.sendEmail({
    to: data.to,
    subject: data.subject,
    body: data.body
  });
  return jsonOut({ success: true, message: 'Gmail alert sent' });
}

function jsonOut(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}"""
}
