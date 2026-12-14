package com.example.util

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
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
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

enum class GmailOtpProviderOption(
    val id: String,
    val title: String,
    val subtitle: String
) {
    EMAIL_API(
        id = "EMAIL_API",
        title = "1. Email API Service",
        subtitle = "Resend • Brevo • SendGrid • Mailgun • Amazon SES"
    ),
    GMAIL_SMTP(
        id = "GMAIL_SMTP",
        title = "2. Direct Gmail SMTP",
        subtitle = "Gmail Host + Port 465/587 + 16-digit App Password"
    ),
    FIREBASE_AUTH(
        id = "FIREBASE_AUTH",
        title = "3. Firebase Auth",
        subtitle = "In-built Firebase Email Verification / Password Reset"
    ),
    APPS_SCRIPT(
        id = "APPS_SCRIPT",
        title = "4. Apps Script / Proxy",
        subtitle = "Google Apps Script ya Server Backend URL"
    );

    companion object {
        fun fromId(raw: String?): GmailOtpProviderOption =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: APPS_SCRIPT
    }
}

enum class EmailApiServiceOption(
    val id: String,
    val label: String,
    val helperHint: String
) {
    RESEND("RESEND", "Resend", "Free testing me apni Resend email par OTP; sabhi ke liye domain verify"),
    BREVO("BREVO", "Brevo", "300 free emails/day • Koi domain nahi chahiye (apni verified Gmail dalein)"),
    SENDGRID("SENDGRID", "SendGrid", "Twilio SendGrid v3 • Verified Single Sender + Bearer API Key"),
    MAILGUN("MAILGUN", "Mailgun", "API Key + Sending Domain (e.g. mg.domain.com)"),
    AMAZON_SES("AMAZON_SES", "Amazon SES", "SES SMTP Endpoint + Access/SMTP Credentials");

    companion object {
        fun fromId(raw: String?): EmailApiServiceOption =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: RESEND
    }
}

data class GmailOtpDispatchResult(
    val success: Boolean,
    val mode: String,
    val message: String
)

/**
 * Dispatches real OTP & test emails via:
 * 1) Professional Email API Services (Resend, Brevo, SendGrid, Mailgun, Amazon SES)
 * 2) Direct Gmail SMTP (Host smtp.gmail.com, Port 465 SSL or 587 STARTTLS, 16-digit Google App Password)
 * With strict SSRF host validation, single-line header sanitization, and never logging secrets/OTPs.
 */
object GmailOtpDispatcher {

    private val secureRandom = SecureRandom()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(true)
            .addNetworkInterceptor { chain ->
                if (!SecurityCryptoHelper.isSafeHttpsUrl(chain.request().url.toString())) {
                    throw SecurityException("Blocked unsafe non-HTTPS or private network target")
                }
                chain.proceed(chain.request())
            }
            .build()
    }

    fun generateNumericOtp(digits: Int): String {
        val cleanDigits = if (digits == 4) 4 else 6
        val min = if (cleanDigits == 4) 1_000 else 100_000
        val bound = if (cleanDigits == 4) 9_000 else 900_000
        return (min + secureRandom.nextInt(bound)).toString()
    }

    /**
     * Normalizes host inputs such as "https://gmail.com" or "gmail.com" -> "smtp.gmail.com"
     * and blocks loopback/private/link-local hosts.
     */
    fun normalizeSmtpHost(rawHost: String?): String {
        val trimmed = rawHost.orEmpty().trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
            .trim()
            .lowercase(Locale.US)

        val candidate = when {
            trimmed.isBlank() -> "smtp.gmail.com"
            trimmed == "gmail.com" || trimmed == "www.gmail.com" || trimmed == "mail.google.com" -> "smtp.gmail.com"
            else -> trimmed
        }
        return if (isSafePublicHost(candidate)) candidate else ""
    }

    fun isSafePublicHost(host: String): Boolean {
        val clean = host.trim().trim('[', ']').lowercase(Locale.US)
        if (clean.isBlank() || !clean.contains(".") || clean.any { it.isWhitespace() || it.code < 32 }) {
            return false
        }
        if (clean == "localhost" ||
            clean.endsWith(".localhost") ||
            clean.endsWith(".local") ||
            clean.endsWith(".internal") ||
            clean.endsWith(".lan") ||
            clean.endsWith(".home") ||
            clean == "metadata.google.internal"
        ) {
            return false
        }
        // Validate via SecurityCryptoHelper's private-IP/SSRF rules by checking https URL form
        return SecurityCryptoHelper.isSafeHttpsUrl("https://$clean")
    }

    fun sanitizeSingleLineHeader(raw: String, maxLen: Int = 180): String {
        return raw.replace(Regex("[\\r\\n\\u0000]+"), " ").trim().take(maxLen)
    }

    fun normalizeAppPassword(raw: String): String {
        return raw.filter { !it.isWhitespace() }
    }

    internal fun buildSmtpMessagePayload(
        cleanSender: String,
        cleanRecipient: String,
        cleanSubject: String,
        body: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val dateFormat = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
        val rfcDate = dateFormat.format(java.util.Date(nowMillis))
        val msgIdRand = secureRandom.nextInt(1_000_000)
        val subjectB64 = Base64.encodeToString(cleanSubject.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val normalizedBody = body.replace("\r\n", "\n").replace("\n", "\r\n")
        val bodyB64 = Base64.encodeToString(normalizedBody.toByteArray(Charsets.UTF_8), Base64.CRLF)
            .trimEnd('\r', '\n')
        return buildString {
            append("Date: ").append(rfcDate).append("\r\n")
            append("Message-ID: <otp.").append(nowMillis).append(".").append(msgIdRand).append("@51club.app>\r\n")
            append("From: 51CLUB <").append(cleanSender).append(">\r\n")
            append("To: <").append(cleanRecipient).append(">\r\n")
            append("Subject: =?UTF-8?B?").append(subjectB64).append("?=\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: base64\r\n")
            append("\r\n")
            append(bodyB64).append("\r\n")
            append(".\r\n")
        }
    }

    suspend fun sendViaSmtp(
        rawHost: String,
        port: Int,
        senderEmail: String,
        appPasswordRaw: String,
        recipientEmail: String,
        subject: String,
        body: String
    ): GmailOtpDispatchResult = withContext(Dispatchers.IO) {
        val host = normalizeSmtpHost(rawHost)
        val cleanPort = if (port == 587) 587 else 465
        val cleanSender = sanitizeSingleLineHeader(senderEmail, 120)
        val cleanRecipient = sanitizeSingleLineHeader(recipientEmail, 120)
        val cleanPassword = normalizeAppPassword(appPasswordRaw)

        if (host.isBlank()) {
            return@withContext GmailOtpDispatchResult(
                false,
                "FAILED",
                "Invalid ya unsafe SMTP Host. Default 'smtp.gmail.com' use karein."
            )
        }
        if (!GmailAlertSender.isValidEmail(cleanSender)) {
            return@withContext GmailOtpDispatchResult(
                false,
                "FAILED",
                "Sahi Sender Gmail ID dalein (e.g. yourname@gmail.com)"
            )
        }
        if (cleanPassword.length < 12) {
            return@withContext GmailOtpDispatchResult(
                false,
                "FAILED",
                "16-digit Google App Password dalein (Google Security -> 2FA -> App Passwords)"
            )
        }
        if (!GmailAlertSender.isValidEmail(cleanRecipient)) {
            return@withContext GmailOtpDispatchResult(
                false,
                "FAILED",
                "Sahi Recipient Gmail ID dalein"
            )
        }

        val cleanSubject = sanitizeSingleLineHeader(subject, 160)
        val messagePayload = buildSmtpMessagePayload(
            cleanSender = cleanSender,
            cleanRecipient = cleanRecipient,
            cleanSubject = cleanSubject,
            body = body
        )

        val firstAttempt = attemptSmtpSend(
            host = host,
            port = cleanPort,
            cleanSender = cleanSender,
            cleanPassword = cleanPassword,
            cleanRecipient = cleanRecipient,
            messagePayload = messagePayload
        )
        if (firstAttempt.first != null) {
            return@withContext firstAttempt.first!!
        }

        // Retry alternate standard SMTP port automatically if network/TLS blocked the chosen port
        val shouldRetryAltPort = firstAttempt.second && (cleanPort == 465 || cleanPort == 587)
        if (shouldRetryAltPort) {
            val altPort = if (cleanPort == 465) 587 else 465
            val retryAttempt = attemptSmtpSend(
                host = host,
                port = altPort,
                cleanSender = cleanSender,
                cleanPassword = cleanPassword,
                cleanRecipient = cleanRecipient,
                messagePayload = messagePayload
            )
            if (retryAttempt.first != null) {
                return@withContext retryAttempt.first!!
            }
            return@withContext GmailOtpDispatchResult(
                success = false,
                mode = "FAILED",
                message = retryAttempt.third
            )
        }

        return@withContext GmailOtpDispatchResult(
            success = false,
            mode = "FAILED",
            message = firstAttempt.third
        )
    }

    /**
     * Returns Triple(resultOrNull, isNetworkOrTlsRetryable, errorDetailMessage).
     */
    private fun attemptSmtpSend(
        host: String,
        port: Int,
        cleanSender: String,
        cleanPassword: String,
        cleanRecipient: String,
        messagePayload: String
    ): Triple<GmailOtpDispatchResult?, Boolean, String> {
        var activeSocket: Socket? = null
        return try {
            val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val socket: SSLSocket = if (port == 465) {
                val plain = Socket().also { s ->
                    s.soTimeout = 20_000
                    s.connect(InetSocketAddress(host, 465), 15_000)
                }
                activeSocket = plain
                (sslFactory.createSocket(plain, host, 465, true) as SSLSocket).also { ssl ->
                    ssl.soTimeout = 20_000
                    applySniHostname(host, ssl)
                    ssl.startHandshake()
                    verifyHostname(host, ssl)
                }
            } else {
                val plain = Socket().also { s ->
                    s.soTimeout = 20_000
                    s.connect(InetSocketAddress(host, 587), 15_000)
                }
                activeSocket = plain
                val plainReader = BufferedReader(InputStreamReader(plain.getInputStream(), Charsets.UTF_8))
                val plainWriter = BufferedWriter(OutputStreamWriter(plain.getOutputStream(), Charsets.UTF_8))

                expectSmtpCode(plainReader, 220, "SMTP greeting")
                sendSmtpCommand(plainWriter, "EHLO 51club.app")
                expectSmtpCode(plainReader, 250, "EHLO")
                sendSmtpCommand(plainWriter, "STARTTLS")
                expectSmtpCode(plainReader, 220, "STARTTLS")

                (sslFactory.createSocket(plain, host, 587, true) as SSLSocket).also { tls ->
                    tls.soTimeout = 20_000
                    applySniHostname(host, tls)
                    tls.startHandshake()
                    verifyHostname(host, tls)
                }
            }
            activeSocket = socket

            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

            if (port == 465) {
                expectSmtpCode(reader, 220, "SMTPS greeting")
            }
            sendSmtpCommand(writer, "EHLO 51club.app")
            val ehloResp = readSmtpResponse(reader)
            if (ehloResp.first != 250) {
                throw IllegalStateException("EHLO failed (${ehloResp.first}): ${ehloResp.second}")
            }

            sendSmtpCommand(writer, "AUTH LOGIN")
            val authPrompt = readSmtpResponse(reader)
            val authResp = if (authPrompt.first == 334) {
                val userB64 = Base64.encodeToString(cleanSender.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                sendSmtpCommand(writer, userB64)
                expectSmtpCode(reader, 334, "AUTH password prompt")

                val passB64 = Base64.encodeToString(cleanPassword.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                sendSmtpCommand(writer, passB64)
                readSmtpResponse(reader)
            } else {
                // Fallback to AUTH PLAIN for servers that prefer single-step SASL PLAIN
                val plainToken = "\u0000$cleanSender\u0000$cleanPassword"
                val plainB64 = Base64.encodeToString(plainToken.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                sendSmtpCommand(writer, "AUTH PLAIN $plainB64")
                readSmtpResponse(reader)
            }

            if (authResp.first != 235) {
                val hint = when (authResp.first) {
                    535, 534 -> "Gmail App Password galat hai ya 2-Step Verification off hai. Normal Gmail password kaam nahi karega — Google Security me 16-digit App Password banakar dalein."
                    else -> "SMTP Auth failed (${authResp.first}): ${authResp.second}"
                }
                return Triple(GmailOtpDispatchResult(false, "FAILED", hint), false, hint)
            }

            sendSmtpCommand(writer, "MAIL FROM:<$cleanSender>")
            expectSmtpCode(reader, 250, "MAIL FROM")

            sendSmtpCommand(writer, "RCPT TO:<$cleanRecipient>")
            expectSmtpCode(reader, 250, "RCPT TO")

            sendSmtpCommand(writer, "DATA")
            expectSmtpCode(reader, 354, "DATA")

            writer.write(messagePayload)
            writer.flush()
            expectSmtpCode(reader, 250, "Message body")

            runCatching {
                sendSmtpCommand(writer, "QUIT")
            }

            Triple(
                GmailOtpDispatchResult(
                    success = true,
                    mode = "SENT_SMTP",
                    message = "✅ Real OTP Gmail SMTP ($host:$port) se $cleanRecipient par bhej diya gaya!"
                ),
                false,
                ""
            )
        } catch (e: Exception) {
            Log.e("GmailOtpDispatcher", "SMTP dispatch error ($host:$port): ${e.javaClass.simpleName}")
            val retryable = e is SSLHandshakeException ||
                e is SSLPeerUnverifiedException ||
                e is java.net.SocketTimeoutException ||
                e is java.net.ConnectException ||
                e is java.io.IOException
            val detail = when (e) {
                is SSLHandshakeException, is SSLPeerUnverifiedException ->
                    "SSL/TLS handshake fail hua ($host:$port). Internet / Port check karein."
                is java.net.SocketTimeoutException, is java.net.ConnectException, is java.net.UnknownHostException ->
                    "SMTP server connect nahi hua ($host:$port). Internet check karein ya Email API / Apps Script try karein."
                else -> "SMTP Error: ${e.localizedMessage ?: "Connection failed"}"
            }
            Triple(null, retryable, detail)
        } finally {
            runCatching { activeSocket?.close() }
        }
    }

    suspend fun sendViaEmailApi(
        serviceId: String,
        apiKeyRaw: String,
        senderEmailRaw: String,
        domainOrEndpointRaw: String,
        recipientEmailRaw: String,
        subject: String,
        body: String
    ): GmailOtpDispatchResult = withContext(Dispatchers.IO) {
        val service = EmailApiServiceOption.fromId(serviceId)
        val apiKey = apiKeyRaw.trim()
        val senderEmail = sanitizeSingleLineHeader(senderEmailRaw, 120)
        val recipientEmail = sanitizeSingleLineHeader(recipientEmailRaw, 120)
        val cleanSubject = sanitizeSingleLineHeader(subject, 160)

        if (apiKey.isBlank()) {
            return@withContext GmailOtpDispatchResult(
                false,
                "FAILED",
                "${service.label} API Key / Credentials set karein"
            )
        }
        if (!GmailAlertSender.isValidEmail(recipientEmail)) {
            return@withContext GmailOtpDispatchResult(false, "FAILED", "Sahi Recipient Gmail ID dalein")
        }

        if (service == EmailApiServiceOption.AMAZON_SES) {
            val sesHost = normalizeSmtpHost(domainOrEndpointRaw.ifBlank { "email-smtp.ap-south-1.amazonaws.com" })
            if (sesHost.isBlank()) {
                return@withContext GmailOtpDispatchResult(
                    false,
                    "FAILED",
                    "Amazon SES SMTP Endpoint dalein (e.g. email-smtp.ap-south-1.amazonaws.com)"
                )
            }
            return@withContext sendViaSmtp(
                rawHost = sesHost,
                port = 465,
                senderEmail = senderEmail,
                appPasswordRaw = apiKey,
                recipientEmail = recipientEmail,
                subject = cleanSubject,
                body = body
            )
        }

        val resolvedSender = if (GmailAlertSender.isValidEmail(senderEmail)) {
            senderEmail
        } else if (service == EmailApiServiceOption.RESEND) {
            "onboarding@resend.dev"
        } else {
            return@withContext GmailOtpDispatchResult(
                false,
                "FAILED",
                "${service.label} ke liye verified Sender Email ID dalein"
            )
        }

        try {
            val request = when (service) {
                EmailApiServiceOption.RESEND -> {
                    val json = JSONObject().apply {
                        put("from", "51CLUB <$resolvedSender>")
                        put("to", JSONArray().put(recipientEmail))
                        put("subject", cleanSubject)
                        put("text", body)
                    }
                    Request.Builder()
                        .url("https://api.resend.com/emails")
                        .addHeader("Authorization", "Bearer $apiKey")
                        .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                EmailApiServiceOption.BREVO -> {
                    val json = JSONObject().apply {
                        put("sender", JSONObject().apply {
                            put("name", "51CLUB")
                            put("email", resolvedSender)
                        })
                        put("to", JSONArray().put(JSONObject().apply {
                            put("email", recipientEmail)
                        }))
                        put("subject", cleanSubject)
                        put("textContent", body)
                    }
                    Request.Builder()
                        .url("https://api.brevo.com/v3/smtp/email")
                        .addHeader("api-key", apiKey)
                        .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                EmailApiServiceOption.SENDGRID -> {
                    val json = JSONObject().apply {
                        put("personalizations", JSONArray().put(JSONObject().apply {
                            put("to", JSONArray().put(JSONObject().apply {
                                put("email", recipientEmail)
                            }))
                        }))
                        put("from", JSONObject().apply {
                            put("email", resolvedSender)
                            put("name", "51CLUB")
                        })
                        put("subject", cleanSubject)
                        put("content", JSONArray().put(JSONObject().apply {
                            put("type", "text/plain")
                            put("value", body)
                        }))
                    }
                    Request.Builder()
                        .url("https://api.sendgrid.com/v3/mail/send")
                        .addHeader("Authorization", "Bearer $apiKey")
                        .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                }
                EmailApiServiceOption.MAILGUN -> {
                    val cleanDomain = domainOrEndpointRaw.trim()
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .substringBefore("/")
                    if (cleanDomain.isBlank() || !isSafePublicHost(cleanDomain)) {
                        return@withContext GmailOtpDispatchResult(
                            false,
                            "FAILED",
                            "Mailgun ke liye valid Sending Domain dalein (e.g. mg.yourdomain.com)"
                        )
                    }
                    val credential = Base64.encodeToString("api:$apiKey".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    val formBody = FormBody.Builder()
                        .add("from", "51CLUB <$resolvedSender>")
                        .add("to", recipientEmail)
                        .add("subject", cleanSubject)
                        .add("text", body)
                        .build()
                    Request.Builder()
                        .url("https://api.mailgun.net/v3/$cleanDomain/messages")
                        .addHeader("Authorization", "Basic $credential")
                        .post(formBody)
                        .build()
                }
                EmailApiServiceOption.AMAZON_SES -> error("Handled above")
            }

            httpClient.newCall(request).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    GmailOtpDispatchResult(
                        success = true,
                        mode = "SENT_${service.id}",
                        message = "✅ Real OTP ${service.label} API se $recipientEmail par bhej diya gaya!"
                    )
                } else {
                    val rawErr = extractApiErrorMessage(rawBody)
                    val friendlyErr = when {
                        service == EmailApiServiceOption.RESEND && resp.code == 403 &&
                            (rawErr.contains("only send testing emails", ignoreCase = true) ||
                                rawErr.contains("verify a domain", ignoreCase = true)) ->
                            "Resend Free limit: onboarding@resend.dev se sirf aapke Resend account email par OTP ja sakta hai. Sabhi players ke liye Resend me Domain verify karein ya Brevo / Direct Gmail SMTP chunein."
                        resp.code == 401 ->
                            "${service.label} API Key galat ya invalid hai. Sahi API Key paste karke Save karein."
                        else -> "${service.label} Error: ${rawErr.ifBlank { "HTTP ${resp.code}: ${resp.message}" }}"
                    }
                    GmailOtpDispatchResult(false, "FAILED", friendlyErr)
                }
            }
        } catch (e: Exception) {
            Log.e("GmailOtpDispatcher", "Email API error (${service.id}): ${e.javaClass.simpleName}")
            GmailOtpDispatchResult(
                success = false,
                mode = "FAILED",
                message = "${service.label} Network Error: ${e.localizedMessage ?: "Request failed"}"
            )
        }
    }

    internal fun extractApiErrorMessage(rawBody: String): String {
        return try {
            val j = JSONObject(rawBody)
            val top = j.optString("message").ifBlank { j.optString("error") }
            if (top.isNotBlank()) return top
            val errors = j.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                errors.optJSONObject(0)?.optString("message").orEmpty()
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    internal fun applySniHostname(host: String, socket: SSLSocket) {
        runCatching {
            val params = socket.sslParameters
            params.serverNames = listOf(SNIHostName(host))
            socket.sslParameters = params
        }
    }

    private fun verifyHostname(host: String, socket: SSLSocket) {
        val verifier = HttpsURLConnection.getDefaultHostnameVerifier()
        if (!verifier.verify(host, socket.session)) {
            throw SSLPeerUnverifiedException("Hostname verification failed for $host")
        }
    }

    private fun sendSmtpCommand(writer: BufferedWriter, command: String) {
        writer.write(command)
        writer.write("\r\n")
        writer.flush()
    }

    private fun expectSmtpCode(reader: BufferedReader, expectedCode: Int, stage: String) {
        val (code, message) = readSmtpResponse(reader)
        if (code != expectedCode) {
            throw IllegalStateException("$stage failed ($code): $message")
        }
    }

    private fun readSmtpResponse(reader: BufferedReader): Pair<Int, String> {
        var code = -1
        val lines = StringBuilder()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.length >= 3) {
                code = line.substring(0, 3).toIntOrNull() ?: code
            }
            if (lines.isNotEmpty()) lines.append(" ")
            lines.append(line.drop(4).ifBlank { line })
            // Multiline SMTP response lines have '-' at index 3; final line has ' ' or length == 3
            if (line.length < 4 || line[3] == ' ') break
        }
        return code to lines.toString().trim()
    }
}
