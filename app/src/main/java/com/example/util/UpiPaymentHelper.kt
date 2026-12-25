package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UpiQrSaveResult(
    val savedToGallery: Boolean,
    val galleryUri: Uri?,
    val shareFileUri: Uri?,
    val message: String
)

object UpiPaymentHelper {

    private val qrHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Builds a clean NPCI-compliant `upi://pay` URI with 2-decimal `am`, unique `tr`, and `tn`.
     */
    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountInr: Double,
        txnRef: String = "51C${System.currentTimeMillis() % 100_000_000L}",
        note: String = "51CLUB Wallet Topup"
    ): String {
        val cleanVpa = upiId.trim()
        val cleanName = payeeName.replace("%20", " ").trim().ifBlank { "51CLUB" }
        val cleanAmount = String.format(Locale.US, "%.2f", amountInr.coerceAtLeast(1.0))
        val cleanRef = txnRef.filter { it.isLetterOrDigit() }.ifBlank { "51CLUB01" }
        val cleanNote = note.trim().ifBlank { "Wallet Recharge" }

        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", cleanVpa)
            .appendQueryParameter("pn", cleanName)
            .appendQueryParameter("tr", cleanRef)
            .appendQueryParameter("tn", cleanNote)
            .appendQueryParameter("am", cleanAmount)
            .appendQueryParameter("cu", "INR")
            .build()
            .toString()
    }

    /**
     * Extracts a 10-digit Indian mobile number when the merchant VPA uses `<mobile>@handle` (e.g. `9876543210@fam`).
     */
    fun extractUpiMobileIfPresent(upiId: String): String? {
        val handle = upiId.trim().substringBefore("@").filter { it.isDigit() }
        return if (handle.length == 10 && handle.firstOrNull() in '6'..'9') handle else null
    }

    private val upiVpaRegex = Regex("(?<![A-Za-z0-9._\\-+])([A-Za-z0-9._\\-+]{2,}@[A-Za-z]{2,})(?![A-Za-z0-9.])")

    /**
     * Masks a UPI ID for player-facing screens so only the last 4 digits (or last 4 handle chars
     * when no digits are present) are visible, e.g. `9876543210@ybl` -> `••••3210`.
     */
    fun maskUpiIdLast4(upiId: String): String {
        val clean = upiId.trim()
        if (clean.isEmpty()) return ""
        val prefix = clean.substringBefore("@")
        val digitsOnly = prefix.filter { it.isDigit() }
        val last4 = when {
            digitsOnly.length >= 4 -> digitsOnly.takeLast(4)
            prefix.length >= 4 -> prefix.takeLast(4)
            digitsOnly.isNotEmpty() -> digitsOnly
            else -> prefix
        }
        return "••••$last4"
    }

    /**
     * Masks any UPI VPAs embedded inside free-form text (like passbook remarks) while leaving
     * regular email addresses (with a dot in the domain) intact.
     */
    fun maskUpiIdsInText(text: String): String {
        if (!text.contains("@")) return text
        return upiVpaRegex.replace(text) { match ->
            val vpa = match.value
            val handle = vpa.substringAfter("@").lowercase(Locale.US)
            if (handle.contains(".")) vpa else maskUpiIdLast4(vpa)
        }
    }

    fun launchUpiIntent(context: Context, uriString: String, packageName: String?) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(uriString)
                if (!packageName.isNullOrBlank()) {
                    setPackage(packageName)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_VIEW, Uri.parse(uriString)),
                    "Pay via UPI"
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(chooser)
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "UPI app open nahi hua. QR Save karke Scan karein ya UPI ID copy karke pay karein.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /**
     * Opens PhonePe / GPay / Paytm home screen directly so user can pay via Scan QR (Gallery) or UPI ID/Mobile
     * without hitting NPCI's P2P `upi://pay` intent security block.
     */
    fun openUpiAppHome(context: Context, packageName: String, appLabel: String): Boolean {
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                true
            } else {
                Toast.makeText(context, "$appLabel phone me install nahi hai", Toast.LENGTH_SHORT).show()
                false
            }
        } catch (_: Exception) {
            Toast.makeText(context, "$appLabel open nahi ho paya", Toast.LENGTH_SHORT).show()
            false
        }
    }

    suspend fun saveQrAndPrepareShare(
        context: Context,
        qrImageUrl: String,
        upiId: String,
        amountInr: Double
    ): UpiQrSaveResult = withContext(Dispatchers.IO) {
        val bitmap: Bitmap? = try {
            val req = Request.Builder().url(qrImageUrl).build()
            qrHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else resp.body?.bytes()?.let { bytes ->
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }
        } catch (_: Exception) {
            null
        }

        if (bitmap == null) {
            return@withContext UpiQrSaveResult(
                savedToGallery = false,
                galleryUri = null,
                shareFileUri = null,
                message = "QR image download nahi ho payi. Internet check karein ya UPI ID (${maskUpiIdLast4(upiId)}) copy karke pay karein."
            )
        }

        val cleanAmt = amountInr.toInt()
        val fileName = "51CLUB_UPI_QR_${cleanAmt}_${System.currentTimeMillis() % 10000}.png"

        val shareUri: Uri? = try {
            val cacheDir = File(context.cacheDir, "upi_qr").apply { mkdirs() }
            val outFile = File(cacheDir, fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        }

        val galleryUri: Uri? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/51CLUB")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val inserted = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (inserted != null) {
                    resolver.openOutputStream(inserted)?.use { os ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, os)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(inserted, values, null, null)
                }
                inserted
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

        UpiQrSaveResult(
            savedToGallery = galleryUri != null,
            galleryUri = galleryUri,
            shareFileUri = shareUri,
            message = if (galleryUri != null) {
                "✅ QR Gallery (Pictures/51CLUB) me save ho gaya! Ab PhonePe -> Scan QR -> Gallery se upload karke ₹$cleanAmt pay karein."
            } else if (shareUri != null) {
                "✅ QR Share ready hai! PhonePe / UPI app select karke scan/pay karein."
            } else {
                "UPI ID (${maskUpiIdLast4(upiId)}) copy karke PhonePe me pay karein."
            }
        )
    }

    fun shareQrToUpiApp(context: Context, shareUri: Uri, packageName: String?, upiId: String, amountInr: Double) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_TEXT, "Pay ₹${amountInr.toInt()} to $upiId")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!packageName.isNullOrBlank()) {
                setPackage(packageName)
            }
        }
        try {
            context.startActivity(shareIntent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(shareIntent).apply { setPackage(null) }
                context.startActivity(
                    Intent.createChooser(fallback, "Share QR to PhonePe / UPI App").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Exception) {
                Toast.makeText(context, "QR Gallery me saved hai — PhonePe Scan QR -> Gallery se chunein.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
