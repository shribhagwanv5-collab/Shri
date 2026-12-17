package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.InputStream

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
        maxWidth: Int = 640,
        maxHeight: Int = 640,
        quality: Int = 52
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
        maxWidth: Int = 720,
        maxHeight: Int = 420,
        maxBytes: Int = 85_000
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
        targetSize: Int = 240,
        maxBytes: Int = 40_000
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

    private val receiptThumbnailCache = android.util.LruCache<Int, Bitmap>(16)

    fun peekSampledBitmap(base64Str: String, maxDim: Int = 720): Bitmap? {
        if (base64Str.isBlank()) return null
        val key = 31 * base64Str.hashCode() + maxDim
        return receiptThumbnailCache.get(key)
    }

    fun base64ToSampledBitmap(base64Str: String, maxDim: Int = 720): Bitmap? {
        if (base64Str.isBlank()) return null
        val cacheKey = 31 * base64Str.hashCode() + maxDim
        receiptThumbnailCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        return try {
            val clean = if (base64Str.contains(",")) {
                base64Str.substringAfter(",")
            } else {
                base64Str
            }
            val decodedBytes = Base64.decode(clean, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / (sampleSize * 2) >= maxDim || bounds.outHeight / (sampleSize * 2) >= maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size, decodeOpts)
            if (bmp != null) {
                receiptThumbnailCache.put(cacheKey, bmp)
            }
            bmp
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding sampled Base64 to Bitmap: ${e.message}")
            null
        }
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
    fun uriToBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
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
}
