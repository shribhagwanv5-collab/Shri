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
            .followRedirects(true)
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

    internal fun validateAppsScriptExecUrl(rawUrl: String): String? {
        val clean = rawUrl.trim().trimEnd('/')
        if (!clean.contains("script.google.com", ignoreCase = true)) return null
        return when {
            clean.contains("/home/projects/", ignoreCase = true) || clean.endsWith("/edit", ignoreCase = true) ->
                "Aapne Apps Script Editor link dala hai. Deploy -> New deployment -> Web app ('Who has access: Anyone') se '/exec' URL copy karke dalein."
            clean.endsWith("/dev", ignoreCase = true) ->
                "Aapne Apps Script '/dev' test URL dala hai. Deploy -> New deployment -> Web app ('Anyone') se '/exec' URL copy karke dalein."
            else -> null
        }
    }

    private fun resolveEndpoint(proxyBaseUrl: String, pathSuffix: String): String {
        val clean = proxyBaseUrl.trim().trimEnd('/')
        if (clean.contains("script.google.com", ignoreCase = true) || clean.endsWith("/exec")) {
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
        validateAppsScriptExecUrl(base)?.let { badUrlMsg ->
            return@withContext ProxyOtpResult(success = false, mode = "FAILED", message = badUrlMsg)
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
                val isHtmlPermissionPage = json == null &&
                    (rawBody.contains("<!doctype html", ignoreCase = true) ||
                        rawBody.contains("<html", ignoreCase = true) ||
                        rawBody.contains("accounts.google.com", ignoreCase = true))
                val ok = resp.isSuccessful && json != null && json.optBoolean("success", true)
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
                    val failMsg = when {
                        isHtmlPermissionPage -> "Apps Script access 'Anyone' par deploy nahi hai ya authorize nahi hua! Apps Script -> Deploy -> New deployment -> Who has access: Anyone chunein."
                        resp.code in 300..399 -> "Apps Script / Proxy URL redirect (${resp.code}) fail hua. Sahi '/exec' Web App URL paste karein."
                        serverMsg.isNotBlank() -> serverMsg
                        else -> "Backend HTTP ${resp.code}: ${resp.message}"
                    }
                    ProxyOtpResult(
                        success = false,
                        mode = "FAILED",
                        message = failMsg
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
        validateAppsScriptExecUrl(base)?.let { badUrlMsg ->
            return@withContext Result.failure(Exception(badUrlMsg))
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
                val isHtmlPermissionPage = json == null &&
                    (rawBody.contains("<!doctype html", ignoreCase = true) ||
                        rawBody.contains("<html", ignoreCase = true))
                val verified = resp.isSuccessful && json != null &&
                    (json.optBoolean("verified", false) || json.optBoolean("success", false))
                if (verified) {
                    Result.success(Unit)
                } else {
                    val errMsg = when {
                        isHtmlPermissionPage -> "Apps Script access 'Anyone' par deploy karein (Sign-in page aa raha hai)."
                        else -> json?.optString("message").orEmpty()
                            .ifBlank { "Galat ya expire OTP! Kripya sahi OTP dalein." }
                    }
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
        validateAppsScriptExecUrl(base)?.let { badUrlMsg ->
            return@withContext EmailDispatchResult(success = false, mode = "FAILED", message = badUrlMsg)
        }

        val senderEmail = (metadata["senderEmail"] as? String)
            ?.trim()?.takeIf { GmailAlertSender.isValidEmail(it) }
            ?: (metadata["from"] as? String)?.trim()?.takeIf { GmailAlertSender.isValidEmail(it) }
            ?: "techboy8416@gmail.com"
        val url = resolveEndpoint(base, "/alert/gmail")
        val payload = JSONObject().apply {
            put("action", "sendAlert")
            put("from", senderEmail)
            put("senderEmail", senderEmail)
            put("replyTo", senderEmail)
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
                val isHtmlPermissionPage = json == null &&
                    (rawBody.contains("<!doctype html", ignoreCase = true) ||
                        rawBody.contains("<html", ignoreCase = true))
                val ok = resp.isSuccessful && json != null && json.optBoolean("success", true)
                if (ok) {
                    EmailDispatchResult(
                        success = true,
                        mode = "SENT_AUTO",
                        message = "Sent via Secure Backend to ${recipients.joinToString(", ")}"
                    )
                } else {
                    val errMsg = if (isHtmlPermissionPage) {
                        "Apps Script 'Anyone' access me deploy nahi hai."
                    } else {
                        json?.optString("message")?.ifBlank { null }
                            ?: "Backend HTTP ${resp.code}: ${resp.message}"
                    }
                    EmailDispatchResult(
                        success = false,
                        mode = "FAILED",
                        message = errMsg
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
// IMPORTANT: Deploy this script while signed in to techboy8416@gmail.com so every email goes FROM techboy8416@gmail.com!
// Secrets stay safely inside Project Settings -> Script Properties (NEVER in APK!)
function doGet(e) {
  return jsonOut({ status: 'ok', service: '51CLUB Secure OTP & Gmail Proxy' });
}

function doPost(e) {
  try {
    var raw = (e && e.postData && e.postData.contents) ? e.postData.contents : '{}';
    var data = JSON.parse(raw);
    var action = data.action || 'sendAlert';
    var cache = CacheService.getScriptCache();
    var props = PropertiesService.getScriptProperties();
    var senderReplyTo = String(data.replyTo || data.senderEmail || data.from || 'techboy8416@gmail.com').trim();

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
        if (!recipient || recipient.indexOf('@') === -1) {
          return jsonOut({ success: false, message: 'Valid Gmail address required.' });
        }
        MailApp.sendEmail({
          to: recipient,
          replyTo: senderReplyTo,
          name: '51CLUB Official',
          subject: '🔐 Real OTP Code - 51CLUB',
          body: 'Aapka ' + purpose + ' Real OTP code hai: ' + otp + '\n\nYeh OTP 5 minute ke liye valid hai.'
        });
        return jsonOut({ success: true, message: '✅ Real OTP aapki Gmail par bhej diya gaya hai! Inbox / Spam check karein.' });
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
        return jsonOut({ verified: false, success: false, message: 'Galat OTP! Kripya Gmail par aaya sahi OTP dalein.' });
      }
      cache.remove(k);
      return jsonOut({ verified: true, success: true, message: 'OTP verified!' });
    }

    // Deposit, Withdrawal & Direct Player Gmail Message (from techboy8416@gmail.com)
    MailApp.sendEmail({
      to: data.to,
      replyTo: senderReplyTo,
      name: '51CLUB Official',
      subject: data.subject,
      body: data.body
    });
    return jsonOut({ success: true, message: 'Gmail message sent from ' + senderReplyTo });
  } catch (err) {
    return jsonOut({
      success: false,
      message: 'Apps Script Error: ' + (err && err.message ? err.message : String(err))
    });
  }
}

function jsonOut(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}"""
}
