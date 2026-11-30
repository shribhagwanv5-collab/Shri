package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.regex.Pattern

object ImageUtils {

    private const val TAG = "ImageUtils"

    /**
     * Reads an image URI, scales it down to fit [maxWidth]x[maxHeight],
     * and encodes it into a compressed JPEG Base64 string (~25KB-45KB).
     * This Base64 string can be saved in Firestore documents and sent
     * across different devices seamlessly.
     */
    fun uriToBase64(
        context: Context,
        uri: Uri,
        maxWidth: Int = 800,
        maxHeight: Int = 800,
        quality: Int = 65
    ): String? {
        return try {
            val contentResolver = context.contentResolver

            // 1. First decode bounds only
            var input: InputStream? = contentResolver.openInputStream(uri) ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, options)
            input?.close()

            val srcWidth = options.outWidth
            val srcHeight = options.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) return null

            // 2. Calculate inSampleSize
            var sampleSize = 1
            while (srcWidth / (sampleSize * 2) >= maxWidth || srcHeight / (sampleSize * 2) >= maxHeight) {
                sampleSize *= 2
            }

            // 3. Decode scaled bitmap
            input = contentResolver.openInputStream(uri) ?: return null
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val sampledBitmap = BitmapFactory.decodeStream(input, null, decodeOptions)
            input.close()

            if (sampledBitmap == null) return null

            // 4. Exact scale if still larger than target bounds
            val scaledBitmap = if (sampledBitmap.width > maxWidth || sampledBitmap.height > maxHeight) {
                val ratio = minOf(
                    maxWidth.toFloat() / sampledBitmap.width.toFloat(),
                    maxHeight.toFloat() / sampledBitmap.height.toFloat()
                )
                val targetW = (sampledBitmap.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (sampledBitmap.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(sampledBitmap, targetW, targetH, true)
            } else {
                sampledBitmap
            }

            // 5. Compress to JPEG
            val baos = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val bytes = baos.toByteArray()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$base64"
        } catch (e: Exception) {
            Log.e(TAG, "Error converting URI to Base64: ${e.message}", e)
            null
        }
    }

    fun uriToCompactBannerBase64(
        context: Context,
        uri: Uri,
        maxWidth: Int = 840,
        maxHeight: Int = 520,
        maxBytes: Int = 135_000
    ): String? {
        return try {
            val contentResolver = context.contentResolver
            var input: InputStream? = contentResolver.openInputStream(uri) ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, options)
            input?.close()

            val srcWidth = options.outWidth
            val srcHeight = options.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) return null

            var sampleSize = 1
            while (srcWidth / (sampleSize * 2) >= maxWidth || srcHeight / (sampleSize * 2) >= maxHeight) {
                sampleSize *= 2
            }

            input = contentResolver.openInputStream(uri) ?: return null
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val sampledBitmap = BitmapFactory.decodeStream(input, null, decodeOptions)
            input.close()
            if (sampledBitmap == null) return null

            val ratio = minOf(
                1f,
                maxWidth.toFloat() / sampledBitmap.width.toFloat(),
                maxHeight.toFloat() / sampledBitmap.height.toFloat()
            )
            val targetW = (sampledBitmap.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (sampledBitmap.height * ratio).toInt().coerceAtLeast(1)
            val scaledBitmap = Bitmap.createScaledBitmap(sampledBitmap, targetW, targetH, true)

            var quality = 72
            var bytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 10
            } while (bytes.size > maxBytes && quality >= 30)

            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$base64"
        } catch (e: Exception) {
            Log.e(TAG, "Error compressing banner image: ${e.message}", e)
            null
        }
    }

    /**
     * Converts a user-selected gallery image URI into a centered 1:1 square JPEG Base64 string
     * (~20KB-60KB), respecting EXIF orientation so selfies never appear sideways.
     */
    fun uriToSquareAvatarBase64(
        context: Context,
        uri: Uri,
        targetSize: Int = 320,
        maxBytes: Int = 65_000
    ): String? {
        return try {
            val cr = context.contentResolver

            val orientation = try {
                cr.openInputStream(uri)?.use { exifStream ->
                    ExifInterface(exifStream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            var input: InputStream? = cr.openInputStream(uri) ?: return null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, boundsOpts)
            input?.close()

            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            while (srcW / (sampleSize * 2) >= targetSize * 2 || srcH / (sampleSize * 2) >= targetSize * 2) {
                sampleSize *= 2
            }

            input = cr.openInputStream(uri) ?: return null
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeStream(input, null, decodeOpts)
            input.close()
            if (decoded == null) return null

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            }
            val oriented = if (!matrix.isIdentity) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            } else {
                decoded
            }

            val side = minOf(oriented.width, oriented.height).coerceAtLeast(1)
            val cropX = ((oriented.width - side) / 2).coerceAtLeast(0)
            val cropY = ((oriented.height - side) / 2).coerceAtLeast(0)
            val squareBmp = Bitmap.createBitmap(oriented, cropX, cropY, side, side)
            val finalBmp = if (squareBmp.width != targetSize) {
                Bitmap.createScaledBitmap(squareBmp, targetSize, targetSize, true)
            } else {
                squareBmp
            }

            var quality = 78
            var bytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                finalBmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 8
            } while (bytes.size > maxBytes && quality >= 30)

            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$base64"
        } catch (e: Exception) {
            Log.e(TAG, "Error encoding avatar photo: ${e.message}", e)
            null
        }
    }

    private val base64ModelCache = android.util.LruCache<Int, ByteArray>(16)

    /**
     * Converts a URL or 'data:image/...;base64,...' string into a Coil-compatible model (ByteArray or URL String).
     * Decoded Base64 byte arrays are cached in RAM to keep pager transitions & scrolling completely smooth.
     */
    fun toCoilModel(source: String): Any? {
        val trimmed = source.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("data:image", ignoreCase = true) || (!trimmed.startsWith("http", ignoreCase = true) && trimmed.length > 200)) {
            val cacheKey = trimmed.hashCode()
            base64ModelCache.get(cacheKey)?.let { return it }
            return try {
                val clean = if (trimmed.contains(",")) trimmed.substringAfter(",") else trimmed
                val decoded = Base64.decode(clean, Base64.DEFAULT)
                base64ModelCache.put(cacheKey, decoded)
                decoded
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding Coil Base64 model: ${e.message}")
                null
            }
        }
        return trimmed
    }

    /**
     * Decodes a Base64 string (with or without 'data:image/...;base64,' prefix) to a Bitmap.
     */
    fun base64ToBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        return try {
            val clean = if (base64Str.contains(",")) {
                base64Str.substringAfter(",")
            } else {
                base64Str
            }
            val decodedBytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding Base64 to Bitmap: ${e.message}")
            null
        }
    }

    /**
     * Loads a Bitmap from a URI, scaled to reasonable dimensions for OCR.
     */
    fun uriToBitmap(context: Context, uri: Uri, maxDim: Int = 1200): Bitmap? {
        return try {
            val cr = context.contentResolver
            var input = cr.openInputStream(uri) ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, options)
            input?.close()

            var sampleSize = 1
            while (options.outWidth / (sampleSize * 2) >= maxDim || options.outHeight / (sampleSize * 2) >= maxDim) {
                sampleSize *= 2
            }

            input = cr.openInputStream(uri) ?: return null
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeStream(input, null, decodeOptions)
            input?.close()
            bmp
        } catch (e: Exception) {
            Log.e(TAG, "Error loading URI to Bitmap: ${e.message}")
            null
        }
    }

    /**
     * Runs ML Kit Text Recognition on the given Bitmap to extract 12-digit UPI UTR / Ref numbers.
     * Looks for 12-digit number sequences (PhonePe, GPay, Paytm, BharatPe, BHIM, Cred, bank UTRs).
     */
    fun extractUtrFromBitmap(bitmap: Bitmap, onResult: (String?) -> Unit) {
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val fullText = visionText.text
                    Log.d(TAG, "Recognized OCR text from receipt: $fullText")

                    // 1. Check line-by-line and block-by-block for UTR/Ref keywords
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            val lineText = line.text
                            val lower = lineText.lowercase()
                            if (lower.contains("utr") || lower.contains("ref") || lower.contains("rrn") ||
                                lower.contains("txn") || lower.contains("upi") || lower.contains("order") || lower.contains("trans")) {
                                val digitsOnly = lineText.filter { it.isDigit() }
                                if (digitsOnly.length >= 12) {
                                    // Extract 12 consecutive digits
                                    val match = Pattern.compile("([0-9]{12})").matcher(digitsOnly)
                                    if (match.find()) {
                                        onResult(match.group(1))
                                        return@addOnSuccessListener
                                    }
                                }
                            }
                        }
                    }

                    // 2. Match specific UTR / UPI Ref patterns (e.g. "UTR: 431289123456", "UPI Ref No: 431289123456", "Google Transaction ID")
                    val utrKeywordPattern = Pattern.compile(
                        "(?:utr|ref|rrn|txn|trans|upi|reference|order|id)[\\s:.-]*([0-9]{12})",
                        Pattern.CASE_INSENSITIVE
                    )
                    val keywordMatcher = utrKeywordPattern.matcher(fullText)
                    if (keywordMatcher.find()) {
                        val matched = keywordMatcher.group(1)
                        if (!matched.isNullOrBlank()) {
                            onResult(matched)
                            return@addOnSuccessListener
                        }
                    }

                    // 3. Match 12 digits separated by spaces or dashes (e.g., "4312 8912 3456" or "4312-8912-3456")
                    val spaced12Pattern = Pattern.compile("([0-9]{3,4}[\\s-][0-9]{3,4}[\\s-][0-9]{3,6})")
                    val spacedMatcher = spaced12Pattern.matcher(fullText)
                    while (spacedMatcher.find()) {
                        val cleaned = spacedMatcher.group(1)?.replace(" ", "")?.replace("-", "")
                        if (cleaned != null && cleaned.length == 12 && cleaned.all { it.isDigit() }) {
                            onResult(cleaned)
                            return@addOnSuccessListener
                        }
                    }

                    // 4. Match any standalone 12-digit number (PhonePe, GPay, Paytm format)
                    val standalone12Pattern = Pattern.compile("\\b([0-9]{12})\\b")
                    val standaloneMatcher = standalone12Pattern.matcher(fullText)
                    if (standaloneMatcher.find()) {
                        val matched = standaloneMatcher.group(1)
                        if (!matched.isNullOrBlank()) {
                            onResult(matched)
                            return@addOnSuccessListener
                        }
                    }

                    // 5. Fallback: Search all continuous digit sequences in the entire text
                    val anyDigitsMatcher = Pattern.compile("([0-9]{12})").matcher(fullText.replace(" ", ""))
                    if (anyDigitsMatcher.find()) {
                        val matched = anyDigitsMatcher.group(1)
                        if (!matched.isNullOrBlank()) {
                            onResult(matched)
                            return@addOnSuccessListener
                        }
                    }

                    onResult(null)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "ML Kit OCR failed: ${e.message}")
                    onResult(null)
                }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during extractUtrFromBitmap: ${e.message}")
            onResult(null)
        }
    }

    /**
     * Runs on-device ML Kit Text Recognition and returns both best-match UTR and full OCR text.
     */
    fun extractReceiptOcrSnapshot(bitmap: Bitmap, onResult: (utr: String?, fullText: String) -> Unit) {
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val fullText = visionText.text.orEmpty()
                    extractUtrFromBitmap(bitmap) { utr ->
                        onResult(utr, fullText)
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "ML Kit snapshot OCR failed: ${e.message}")
                    onResult(null, "")
                }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during extractReceiptOcrSnapshot: ${e.message}")
            onResult(null, "")
        }
    }
}
