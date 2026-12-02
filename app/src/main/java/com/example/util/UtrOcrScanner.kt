package com.example.util

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

data class UtrScanResult(
    val detectedUtr: String? = null,
    val fullText: String = "",
    val detectedApp: String = "UPI"
)

object UtrOcrScanner {
    private const val TAG = "UtrOcrScanner"

    private val keywordInlineRegex = Regex(
        pattern = """(?i)(?:utr(?:\s*no\.?|\s*number|\s*id)?|upi\s*(?:transaction|txn|ref(?:erence)?)\s*(?:id|no\.?|number)?|ref(?:erence)?\s*(?:id|no\.?|number)|rrn(?:\s*no\.?)?|bank\s*ref(?:erence)?\s*(?:id|no\.?)?)\s*[:#\-]?\s*([0-9][0-9\s\-]{10,16}[0-9])"""
    )

    private val keywordHeaderRegex = Regex(
        pattern = """(?i).*\b(utr|upi\s*transaction\s*id|upi\s*ref(?:\.|erence)?\s*(?:id|no)?|rrn|reference\s*(?:id|no|number)|bank\s*ref)\b.*"""
    )

    private val groupedTwelveDigitsRegex = Regex("""(?<!\+)\b(\d{4})[\s\-]?(\d{4})[\s\-]?(\d{4})\b""")
    private val plainTwelveDigitsRegex = Regex("""(?<!\+)(?<!\d)(\d{12})(?!\d)""")

    fun detectPaymentAppFromText(rawText: String): String {
        val lower = rawText.lowercase(Locale.US)
        return when {
            lower.contains("phonepe") -> "PhonePe"
            lower.contains("google pay") || lower.contains("gpay") || lower.contains("tez") -> "Google Pay"
            lower.contains("paytm") -> "Paytm"
            lower.contains("bhim") -> "BHIM"
            lower.contains("cred") -> "CRED"
            lower.contains("amazon pay") -> "Amazon Pay"
            else -> "UPI"
        }
    }

    fun extractBestUtrFromText(rawText: String): String? {
        if (rawText.isBlank()) return null

        // 1. Explicit keyword + 12 digits on the same line (e.g. "UTR: 6123 4567 8901")
        keywordInlineRegex.findAll(rawText).forEach { match ->
            val digits = match.groupValues.getOrNull(1).orEmpty().filter { it.isDigit() }
            if (digits.length == 12) {
                return digits
            }
        }

        // 2. Keyword header line followed by 12 digits on next 1-2 lines (PhonePe / Google Pay layout)
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for (i in lines.indices) {
            if (keywordHeaderRegex.matches(lines[i])) {
                for (offset in 1..2) {
                    val nextLine = lines.getOrNull(i + offset) ?: continue
                    val candidateDigits = nextLine.filter { it.isDigit() }
                    if (candidateDigits.length == 12) {
                        return candidateDigits
                    }
                    plainTwelveDigitsRegex.find(nextLine)?.groupValues?.getOrNull(1)?.let {
                        return it
                    }
                    groupedTwelveDigitsRegex.find(nextLine)?.let { g ->
                        val joined = g.groupValues[1] + g.groupValues[2] + g.groupValues[3]
                        if (joined.length == 12) return joined
                    }
                }
            }
        }

        // 3. Standalone 12-digit number (skipping "+91..." phone numbers and pure year timestamps like 202612021234 if avoidable)
        val candidates = mutableListOf<String>()
        plainTwelveDigitsRegex.findAll(rawText).forEach { m ->
            val token = m.groupValues[1]
            val start = m.range.first
            val prefix = rawText.substring((start - 3).coerceAtLeast(0), start)
            val isPlus91Phone = prefix.contains("+") && token.startsWith("91")
            if (!isPlus91Phone) {
                candidates.add(token)
            }
        }
        groupedTwelveDigitsRegex.findAll(rawText).forEach { m ->
            val joined = m.groupValues[1] + m.groupValues[2] + m.groupValues[3]
            if (joined.length == 12 && joined !in candidates) {
                candidates.add(joined)
            }
        }

        return candidates.firstOrNull { !it.startsWith("0000") }
    }

    suspend fun scanBitmapForUtr(bitmap: Bitmap): UtrScanResult {
        return try {
            val recognizedText = recognizeTextOnDevice(bitmap)
            UtrScanResult(
                detectedUtr = extractBestUtrFromText(recognizedText),
                fullText = recognizedText,
                detectedApp = detectPaymentAppFromText(recognizedText)
            )
        } catch (e: Throwable) {
            Log.e(TAG, "On-device UTR OCR scan failed: ${e.message}")
            UtrScanResult()
        }
    }

    private suspend fun recognizeTextOnDevice(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            try {
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val image = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        try {
                            recognizer.close()
                        } catch (_: Exception) {
                        }
                        if (cont.isActive) {
                            cont.resume(visionText.text.orEmpty())
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "ML Kit text recognition failed: ${e.message}")
                        try {
                            recognizer.close()
                        } catch (_: Exception) {
                        }
                        if (cont.isActive) {
                            cont.resume("")
                        }
                    }
            } catch (t: Throwable) {
                Log.w(TAG, "ML Kit unavailable in current runtime: ${t.message}")
                if (cont.isActive) {
                    cont.resume("")
                }
            }
        }
}
