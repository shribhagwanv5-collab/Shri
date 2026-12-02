package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "PaymentVerificationAi"

enum class VerificationStatus {
    AI_VERIFIED_AUTHENTIC,
    NEEDS_ADMIN_REVIEW,
    FAKE_OR_MISMATCH,
    ERROR
}

data class PaymentVerificationRequest(
    val expectedAmount: Double,
    val expectedUtr: String,
    val expectedUpiId: String,
    val ocrText: String = "",
    val hasScreenshotBitmap: Boolean = false,
    val receiptBitmap: Bitmap? = null,
    val context: Context? = null
)

data class PaymentVerificationResult(
    val status: VerificationStatus,
    val summaryHeadline: String,
    val details: String,
    val detectedUtr: String? = null,
    val detectedAmount: Double? = null,
    val detectedAppName: String = "",
    val confidenceScore: Int = 0,
    val isAuthentic: Boolean = false,
    val hasPaidKeywords: Boolean = false,
    val receiverMatched: Boolean = false,
    val errorMessage: String? = null
)

/**
 * AI payment screenshot verification interface powered by Firebase AI Logic (Gemini Vision).
 */
interface PaymentVerificationAiService {
    suspend fun verifyPaymentReceipt(
        request: PaymentVerificationRequest
    ): PaymentVerificationResult
}

/**
 * Live multimodal Gemini Vision payment receipt verifier using Firebase AI Logic (`Firebase.ai`).
 * Verifies authenticity of Indian UPI / Bank payment receipts and returns structured verification results.
 */
class FirebaseAiPaymentVerificationService : PaymentVerificationAiService {

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "isAuthenticPaymentScreenshot" to Schema.boolean(
                description = "True only if this is a genuine, unedited Indian payment app (PhonePe, GPay, Paytm, BHIM, Cred, Bank) transaction screenshot without tampered fonts or fake overlays."
            ),
            "paymentStatus" to Schema.enumeration(
                values = listOf("SUCCESS", "PENDING", "FAILED", "NOT_A_RECEIPT"),
                description = "Transaction completion status shown on the screenshot."
            ),
            "detectedAmountInr" to Schema.double(
                description = "Exact numeric payment amount in INR shown in the receipt (0.0 if unreadable)."
            ),
            "detectedUtr" to Schema.string(
                description = "Extracted 12-digit UPI UTR / Reference / Transaction number digits only, or empty string if absent."
            ),
            "receiverUpiOrName" to Schema.string(
                description = "Recipient UPI ID or payee name shown in the receipt."
            ),
            "paymentApp" to Schema.string(
                description = "Detected payment app name such as PhonePe, Google Pay, Paytm, BHIM, Cred, or Bank."
            ),
            "confidenceScore" to Schema.integer(
                description = "Confidence percentage from 0 to 100 that this screenshot is an original paid receipt."
            ),
            "reason" to Schema.string(
                description = "Short 1-sentence explanation of why the receipt is authentic or why it failed checks."
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
            }
        )
    }

    override suspend fun verifyPaymentReceipt(
        request: PaymentVerificationRequest
    ): PaymentVerificationResult {
        val bmp = request.receiptBitmap
        if (bmp == null) {
            return PaymentVerificationResult(
                status = VerificationStatus.NEEDS_ADMIN_REVIEW,
                summaryHeadline = "Screenshot Required for AI Verification",
                details = "Please attach a clear payment receipt screenshot first."
            )
        }

        val scaledBitmap = scaleBitmapForAi(bmp)
        val prompt = buildString {
            appendLine("You are an Indian UPI & Bank Payment Fraud Verification Expert.")
            appendLine("Carefully inspect the attached payment screenshot image.")
            appendLine("Verify whether this is an ORIGINAL, unedited, completed payment receipt (PhonePe, Google Pay, Paytm, BHIM, Cred, or Bank App).")
            appendLine("Expected Deposit Amount: INR ${String.format(Locale.US, "%.2f", request.expectedAmount)}")
            if (request.expectedUtr.isNotBlank()) {
                appendLine("User Entered UTR: ${request.expectedUtr.trim()}")
            }
            if (request.expectedUpiId.isNotBlank()) {
                appendLine("Expected Merchant UPI ID: ${request.expectedUpiId.trim()}")
            }
            if (request.ocrText.isNotBlank()) {
                appendLine("On-device OCR text hint: ${request.ocrText.take(600)}")
            }
            appendLine("Rules:")
            appendLine("1. Set isAuthenticPaymentScreenshot=false if fonts/numbers look edited, photoshopped, cropped to hide failed status, or if it is a gallery photo/meme/chat/QR-request screen instead of a paid receipt.")
            appendLine("2. Set paymentStatus='SUCCESS' ONLY if the receipt clearly shows Completed / Paid / Payment Successful.")
            appendLine("3. Extract exact numeric INR amount and 12-digit UTR/UPI Ref digits.")
        }

        request.context?.let { ctx ->
            val appCtx = ctx.applicationContext ?: ctx
            ensureFirebaseInitialized(appCtx)
            configureAppCheckIfNeeded(appCtx)
        }

        val appReady = try {
            val ctx = request.context?.applicationContext ?: request.context
            if (ctx != null) {
                FirebaseApp.getApps(ctx).isNotEmpty() || ensureFirebaseInitialized(ctx)
            } else {
                FirebaseApp.getInstance()
                true
            }
        } catch (_: Exception) {
            false
        }

        if (!appReady) {
            val detail = lastFirebaseInitError?.takeIf { it.isNotBlank() }
            return PaymentVerificationResult(
                status = VerificationStatus.NEEDS_ADMIN_REVIEW,
                summaryHeadline = "Screenshot Saved for Admin Review",
                details = "Firebase AI service is not initialized on this build. Your receipt screenshot can be submitted for quick Admin approval.",
                errorMessage = if (detail != null) "FirebaseApp not initialized ($detail)" else "FirebaseApp not initialized"
            )
        }

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        image(scaledBitmap)
                        text(prompt)
                    }
                )
            }
            val rawJson = response.text?.trim().orEmpty()
            if (rawJson.isBlank()) {
                PaymentVerificationResult(
                    status = VerificationStatus.ERROR,
                    summaryHeadline = "AI Verification Error",
                    details = "AI model returned an empty response.",
                    errorMessage = "Empty AI response"
                )
            } else {
                evaluateAiReceiptJson(rawJson, request)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI receipt verification timed out", e)
            PaymentVerificationResult(
                status = VerificationStatus.ERROR,
                summaryHeadline = "AI Verification Timed Out",
                details = "Verification took longer than 60s. Please retry or submit for Admin review.",
                errorMessage = "Request timed out after 60 seconds."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI receipt verification failed", e)
            PaymentVerificationResult(
                status = VerificationStatus.ERROR,
                summaryHeadline = "AI Verification Unavailable",
                details = e.localizedMessage ?: "Failed to connect to Firebase AI verification.",
                errorMessage = e.localizedMessage ?: "Verification error"
            )
        }
    }

    private fun scaleBitmapForAi(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w.toFloat(), maxDim.toFloat() / h.toFloat())
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    companion object {
        fun evaluateAiReceiptJson(
            rawJson: String,
            request: PaymentVerificationRequest
        ): PaymentVerificationResult {
            val json = JSONObject(rawJson)
            val isAuthentic = json.optBoolean("isAuthenticPaymentScreenshot", false)
            val paymentStatus = json.optString("paymentStatus", "NOT_A_RECEIPT").trim().uppercase(Locale.US)
            val detectedAmount = json.optDouble("detectedAmountInr", 0.0)
            val rawDetectedUtr = json.optString("detectedUtr", "").filter { it.isDigit() }
            val receiver = json.optString("receiverUpiOrName", "").trim()
            val appName = json.optString("paymentApp", "UPI").trim().ifBlank { "UPI" }
            val confidence = json.optInt("confidenceScore", 0).coerceIn(0, 100)
            val reason = json.optString("reason", "").trim()

            val expectedUtrDigits = request.expectedUtr.filter { it.isDigit() }
            val amountMatches = detectedAmount > 0.0 &&
                kotlin.math.abs(detectedAmount - request.expectedAmount) < 1.0
            val utrMatchesOrAutoExtracted = when {
                expectedUtrDigits.length >= 8 && rawDetectedUtr.length >= 8 ->
                    expectedUtrDigits == rawDetectedUtr ||
                        rawDetectedUtr.contains(expectedUtrDigits) ||
                        expectedUtrDigits.contains(rawDetectedUtr)
                rawDetectedUtr.length >= 8 -> true
                expectedUtrDigits.length >= 8 -> true
                else -> false
            }

            val upiExpected = request.expectedUpiId.trim().lowercase(Locale.US)
            val receiverMatches = upiExpected.isBlank() ||
                receiver.lowercase(Locale.US).contains(upiExpected.substringBefore("@"))

            val finalStatus = when {
                !isAuthentic || paymentStatus == "FAILED" || paymentStatus == "PENDING" || paymentStatus == "NOT_A_RECEIPT" ->
                    VerificationStatus.FAKE_OR_MISMATCH
                !amountMatches ->
                    VerificationStatus.FAKE_OR_MISMATCH
                expectedUtrDigits.length >= 8 && rawDetectedUtr.length >= 8 && !utrMatchesOrAutoExtracted ->
                    VerificationStatus.FAKE_OR_MISMATCH
                isAuthentic && paymentStatus == "SUCCESS" && amountMatches && utrMatchesOrAutoExtracted && confidence >= 75 ->
                    VerificationStatus.AI_VERIFIED_AUTHENTIC
                else ->
                    VerificationStatus.NEEDS_ADMIN_REVIEW
            }

            val finalUtr = rawDetectedUtr.takeIf { it.length >= 8 }
                ?: expectedUtrDigits.takeIf { it.length >= 8 }

            val headline = when (finalStatus) {
                VerificationStatus.AI_VERIFIED_AUTHENTIC ->
                    "✅ AI Verified Original Receipt ($appName • $confidence%)"
                VerificationStatus.FAKE_OR_MISMATCH ->
                    "❌ AI Receipt Mismatch / Rejected"
                VerificationStatus.NEEDS_ADMIN_REVIEW ->
                    "⚠️ AI Needs Manual Admin Verification ($confidence%)"
                VerificationStatus.ERROR ->
                    "⚠️ AI Verification Error"
            }

            val detailsText = buildString {
                if (reason.isNotBlank()) {
                    append(reason)
                    append(" • ")
                }
                append("Status: $paymentStatus")
                if (detectedAmount > 0.0) {
                    append(" • ₹${String.format(Locale.US, "%.0f", detectedAmount)}")
                }
                if (!finalUtr.isNullOrBlank()) {
                    append(" • UTR: $finalUtr")
                }
                if (receiver.isNotBlank()) {
                    append(" • To: $receiver")
                }
            }

            return PaymentVerificationResult(
                status = finalStatus,
                summaryHeadline = headline,
                details = detailsText,
                detectedUtr = finalUtr,
                detectedAmount = detectedAmount.takeIf { it > 0.0 },
                detectedAppName = appName,
                confidenceScore = confidence,
                isAuthentic = isAuthentic,
                hasPaidKeywords = paymentStatus == "SUCCESS",
                receiverMatched = receiverMatches
            )
        }
    }
}

object PaymentVerificationProvider {
    @Volatile
    var service: PaymentVerificationAiService = FirebaseAiPaymentVerificationService()
}
