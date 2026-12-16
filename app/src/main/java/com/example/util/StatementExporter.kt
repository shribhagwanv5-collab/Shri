package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.TransactionRecord
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

data class StatementExportResult(
    val success: Boolean,
    val fileName: String,
    val mimeType: String,
    val cacheFile: File? = null,
    val downloadUri: Uri? = null,
    val savedLocationLabel: String = "",
    val errorMessage: String? = null
)

object StatementExporter {

    private fun filterTransactions(
        transactions: List<TransactionRecord>,
        typeFilter: String
    ): List<TransactionRecord> {
        return when (typeFilter.uppercase(Locale.US)) {
            "DEPOSIT" -> transactions.filter { it.type == TransactionType.DEPOSIT }
            "WITHDRAWAL" -> transactions.filter { it.type == TransactionType.WITHDRAWAL }
            "DEP_WITHDRAW", "DEPOSIT_WITHDRAWAL" -> transactions.filter {
                it.type == TransactionType.DEPOSIT || it.type == TransactionType.WITHDRAWAL
            }
            "PROFIT" -> transactions.filter {
                it.type == TransactionType.BONUS_CREDIT ||
                    it.paymentMethod.contains("Hourly", ignoreCase = true) ||
                    it.paymentMethod.contains("Daily Plan", ignoreCase = true)
            }
            "GAMES" -> transactions.filter {
                it.type == TransactionType.GAME_BET || it.type == TransactionType.GAME_WIN
            }
            "WINS" -> transactions.filter { it.type == TransactionType.GAME_WIN }
            "REFUND", "REFUNDS" -> transactions.filter {
                it.id.startsWith("REF-", ignoreCase = true) ||
                    it.paymentMethod.contains("Refund", ignoreCase = true) ||
                    it.remarks.contains("REFUND", ignoreCase = true)
            }
            else -> transactions
        }.sortedByDescending { it.timestamp }
    }

    private fun ensureCacheFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "statements").apply { if (!exists()) mkdirs() }
        // Keep only the 4 most recent cached export files so app storage stays minimal
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { old ->
            runCatching { old.delete() }
        }
        return File(dir, fileName)
    }

    private fun saveBytesToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Pair<Uri?, String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/51CLUBStatements")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri to "Downloads/51CLUBStatements/$fileName"
                } else {
                    null to "App Cache ($fileName)"
                }
            } catch (_: Exception) {
                null to "App Cache ($fileName)"
            }
        } else {
            null to "App Storage ($fileName)"
        }
    }

    fun generateAndSaveCsvStatement(
        context: Context,
        transactions: List<TransactionRecord>,
        userMobile: String,
        userName: String = "Player",
        userId: String = "",
        typeFilter: String = "DEP_WITHDRAW"
    ): StatementExportResult {
        val filtered = filterTransactions(transactions, typeFilter)
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTag = typeFilter.uppercase(Locale.US)
        val fileName = "51CLUB_${safeTag}_Statement_$dateStr.csv"

        return try {
            val sb = StringBuilder()
            sb.append("51CLUB - Account Statement ($safeTag)\n")
            sb.append("Player Name,$userName,Game ID,$userId,Mobile,+91 $userMobile\n")
            sb.append("Generated At,${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())},Total Records,${filtered.size}\n\n")
            sb.append("Transaction ID,Date & Time,Type,Amount (INR),Status,Payment Method,UTR / Ref Number,Remarks\n")

            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            for (txn in filtered) {
                val dateFormatted = sdf.format(Date(txn.timestamp))
                val cleanRemarks = txn.remarks.replace(",", " ").replace("\n", " ")
                val cleanMethod = txn.paymentMethod.replace(",", " ").replace("\n", " ")
                val cleanUtr = txn.utrNumber.replace(",", " ")
                sb.append("${txn.id},$dateFormatted,${txn.type.title},${String.format(Locale.US, "%.2f", txn.amount)},${txn.status.label},$cleanMethod,$cleanUtr,$cleanRemarks\n")
            }

            val bytes = sb.toString().toByteArray(Charsets.UTF_8)
            val cacheFile = ensureCacheFile(context, fileName)
            FileOutputStream(cacheFile).use { it.write(bytes) }

            val (downloadUri, locLabel) = saveBytesToDownloads(context, fileName, "text/csv", bytes)
            StatementExportResult(
                success = true,
                fileName = fileName,
                mimeType = "text/csv",
                cacheFile = cacheFile,
                downloadUri = downloadUri,
                savedLocationLabel = locLabel
            )
        } catch (e: Exception) {
            e.printStackTrace()
            StatementExportResult(
                success = false,
                fileName = fileName,
                mimeType = "text/csv",
                errorMessage = e.message ?: "CSV export error"
            )
        }
    }

    fun generateAndSavePdfStatement(
        context: Context,
        transactions: List<TransactionRecord>,
        userMobile: String,
        userName: String = "Player",
        userId: String = "",
        typeFilter: String = "DEP_WITHDRAW"
    ): StatementExportResult {
        val filtered = filterTransactions(transactions, typeFilter)
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTag = typeFilter.uppercase(Locale.US)
        val fileName = "51CLUB_${safeTag}_Statement_$dateStr.pdf"

        val pdfDocument = PdfDocument()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 32f

            val headerPaint = Paint().apply {
                color = AndroidColor.rgb(20, 24, 36)
                style = Paint.Style.FILL
            }
            val goldPaint = Paint().apply {
                color = AndroidColor.rgb(218, 165, 32)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subHeaderPaint = Paint().apply {
                color = AndroidColor.WHITE
                textSize = 10f
                isAntiAlias = true
            }
            val labelPaint = Paint().apply {
                color = AndroidColor.rgb(70, 80, 95)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val textPaint = Paint().apply {
                color = AndroidColor.rgb(25, 30, 42)
                textSize = 9f
                isAntiAlias = true
            }
            val boldTextPaint = Paint().apply {
                color = AndroidColor.rgb(20, 25, 35)
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val greenPaint = Paint().apply {
                color = AndroidColor.rgb(0, 145, 70)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val redPaint = Paint().apply {
                color = AndroidColor.rgb(198, 40, 40)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val boxFillPaint = Paint().apply {
                color = AndroidColor.rgb(245, 247, 250)
                style = Paint.Style.FILL
            }
            val tableHeaderFillPaint = Paint().apply {
                color = AndroidColor.rgb(35, 43, 62)
                style = Paint.Style.FILL
            }
            val linePaint = Paint().apply {
                color = AndroidColor.rgb(215, 220, 228)
                strokeWidth = 0.8f
            }

            val totalDeposited = transactions
                .filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }
                .sumOf { it.amount }
            val totalWithdrawn = transactions
                .filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }
                .sumOf { it.amount }
            val pendingCount = filtered.count { it.status == TransactionStatus.PENDING }

            val sdf = SimpleDateFormat("dd/MM/yy HH:mm", Locale.US)
            val generatedText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

            val rowsPerPageFirst = 22
            val rowsPerPageNext = 28
            val rowChunks = mutableListOf<List<TransactionRecord>>()
            if (filtered.isEmpty()) {
                rowChunks.add(emptyList())
            } else {
                var offset = 0
                var first = true
                while (offset < filtered.size) {
                    val limit = if (first) rowsPerPageFirst else rowsPerPageNext
                    rowChunks.add(filtered.subList(offset, minOf(offset + limit, filtered.size)))
                    offset += limit
                    first = false
                }
            }

            var globalIndex = 1
            for ((pageIdx, chunk) in rowChunks.withIndex()) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                var y = margin

                if (pageIdx == 0) {
                    // Header Banner
                    canvas.drawRect(margin, y, pageWidth - margin, y + 66f, headerPaint)
                    canvas.drawText("51CLUB — DEPOSIT & PAYOUT STATEMENT", margin + 14f, y + 26f, goldPaint)
                    canvas.drawText(
                        "Filter: $safeTag  |  Generated: $generatedText",
                        margin + 14f,
                        y + 44f,
                        subHeaderPaint
                    )
                    canvas.drawText(
                        "Account: $userName (${userId.ifBlank { "PLAYER" }}) • +91 $userMobile",
                        margin + 14f,
                        y + 58f,
                        subHeaderPaint
                    )
                    y += 78f

                    // Summary Box
                    canvas.drawRect(margin, y, pageWidth - margin, y + 54f, boxFillPaint)
                    canvas.drawRect(margin, y, pageWidth - margin, y + 54f, Paint(linePaint).apply { style = Paint.Style.STROKE })
                    canvas.drawText("SUCCESS DEPOSITS", margin + 14f, y + 18f, labelPaint)
                    canvas.drawText("₹${String.format(Locale.US, "%.2f", totalDeposited)}", margin + 14f, y + 38f, greenPaint)

                    canvas.drawText("SUCCESS WITHDRAWALS", margin + 190f, y + 18f, labelPaint)
                    canvas.drawText("₹${String.format(Locale.US, "%.2f", totalWithdrawn)}", margin + 190f, y + 38f, boldTextPaint)

                    canvas.drawText("RECORDS / PENDING", margin + 380f, y + 18f, labelPaint)
                    canvas.drawText("${filtered.size} Txns ($pendingCount Pending)", margin + 380f, y + 38f, boldTextPaint)
                    y += 68f
                } else {
                    canvas.drawText("51CLUB — STATEMENT (CONTINUED)", margin, y + 12f, boldTextPaint)
                    y += 26f
                }

                // Table Header
                val colX = floatArrayOf(
                    margin + 6f,      // #
                    margin + 28f,     // Date
                    margin + 115f,    // ID
                    margin + 195f,    // Type
                    margin + 285f,    // Amount
                    margin + 360f,    // Status
                    margin + 442f     // UTR / Method
                )
                canvas.drawRect(margin, y, pageWidth - margin, y + 22f, tableHeaderFillPaint)
                val thPaint = Paint(subHeaderPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 8.5f }
                canvas.drawText("#", colX[0], y + 14f, thPaint)
                canvas.drawText("Date / Time", colX[1], y + 14f, thPaint)
                canvas.drawText("Txn ID", colX[2], y + 14f, thPaint)
                canvas.drawText("Type", colX[3], y + 14f, thPaint)
                canvas.drawText("Amount", colX[4], y + 14f, thPaint)
                canvas.drawText("Status", colX[5], y + 14f, thPaint)
                canvas.drawText("UTR / Details", colX[6], y + 14f, thPaint)
                y += 24f

                if (chunk.isEmpty()) {
                    canvas.drawText("No transactions found for $safeTag filter.", margin + 12f, y + 24f, labelPaint)
                } else {
                    for (txn in chunk) {
                        if (globalIndex % 2 == 0) {
                            canvas.drawRect(margin, y, pageWidth - margin, y + 22f, boxFillPaint)
                        }
                        val isCredit = txn.type == TransactionType.DEPOSIT ||
                            txn.type == TransactionType.GAME_WIN ||
                            txn.type == TransactionType.ADMIN_CREDIT ||
                            txn.type == TransactionType.BONUS_CREDIT
                        val amtText = "${if (isCredit) "+" else "-"}₹${String.format(Locale.US, "%.2f", txn.amount)}"
                        val amtPaint = if (isCredit) greenPaint else redPaint

                        val shortType = when (txn.type) {
                            TransactionType.DEPOSIT -> "Deposit"
                            TransactionType.WITHDRAWAL -> "Withdraw"
                            TransactionType.GAME_BET -> "Game Bet"
                            TransactionType.GAME_WIN -> "Game Win"
                            TransactionType.BONUS_CREDIT -> "Bonus"
                            TransactionType.ADMIN_CREDIT -> "Admin +"
                            TransactionType.ADMIN_DEBIT -> "Admin -"
                            TransactionType.ADMIN_BALANCE_ADJUST -> "Adjust"
                        }
                        val shortStatus = when (txn.status) {
                            TransactionStatus.APPROVED -> "SUCCESS"
                            TransactionStatus.PENDING -> "PENDING"
                            TransactionStatus.REJECTED -> "REJECTED"
                        }
                        val detail = txn.utrNumber.ifBlank { txn.paymentMethod }.take(16)

                        canvas.drawText("$globalIndex", colX[0], y + 14f, textPaint)
                        canvas.drawText(sdf.format(Date(txn.timestamp)), colX[1], y + 14f, textPaint)
                        canvas.drawText(txn.id.take(12), colX[2], y + 14f, textPaint)
                        canvas.drawText(shortType, colX[3], y + 14f, boldTextPaint)
                        canvas.drawText(amtText, colX[4], y + 14f, amtPaint)
                        canvas.drawText(shortStatus, colX[5], y + 14f, textPaint)
                        canvas.drawText(detail, colX[6], y + 14f, textPaint)

                        canvas.drawLine(margin, y + 22f, pageWidth - margin, y + 22f, linePaint)
                        y += 23f
                        globalIndex++
                    }
                }

                // Footer
                canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
                canvas.drawText(
                    "51CLUB • Official Digital Statement • Page ${pageIdx + 1} of ${rowChunks.size}",
                    margin,
                    pageHeight - 20f,
                    labelPaint
                )
                pdfDocument.finishPage(page)
            }

            val cacheFile = ensureCacheFile(context, fileName)
            FileOutputStream(cacheFile).use { fos ->
                pdfDocument.writeTo(fos)
            }
            val bytes = cacheFile.readBytes()
            val (downloadUri, locLabel) = saveBytesToDownloads(context, fileName, "application/pdf", bytes)

            StatementExportResult(
                success = true,
                fileName = fileName,
                mimeType = "application/pdf",
                cacheFile = cacheFile,
                downloadUri = downloadUri,
                savedLocationLabel = locLabel
            )
        } catch (e: Exception) {
            e.printStackTrace()
            StatementExportResult(
                success = false,
                fileName = fileName,
                mimeType = "application/pdf",
                errorMessage = e.message ?: "PDF export error"
            )
        } finally {
            try { pdfDocument.close() } catch (_: Exception) {}
        }
    }

    fun openExportedFile(context: Context, result: StatementExportResult): Boolean {
        return try {
            val uri = result.cacheFile?.let {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
            } ?: result.downloadUri ?: return false

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, result.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(viewIntent, "Open ${result.fileName}"))
            true
        } catch (_: Exception) {
            shareExportedFile(context, result, "Share ${result.fileName}")
        }
    }

    fun shareExportedFile(context: Context, result: StatementExportResult, title: String = "Share Statement"): Boolean {
        return try {
            val uri = result.cacheFile?.let {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
            } ?: result.downloadUri ?: return false

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = result.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, title))
            true
        } catch (_: Exception) {
            false
        }
    }

    // Backward-compatible helpers
    fun generateCsvStatement(
        context: Context,
        transactions: List<TransactionRecord>,
        userMobile: String,
        typeFilter: String = "ALL"
    ): File? = generateAndSaveCsvStatement(context, transactions, userMobile, typeFilter = typeFilter).cacheFile

    fun generatePdfReportText(
        transactions: List<TransactionRecord>,
        userMobile: String,
        userName: String,
        typeFilter: String = "ALL"
    ): String {
        val filtered = filterTransactions(transactions, typeFilter)
        val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())
        val totalDeposit = transactions.filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }.sumOf { it.amount }
        val totalWithdraw = transactions.filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }.sumOf { it.amount }

        val sb = StringBuilder()
        sb.append("51CLUB - OFFICIAL PASSBOOK\n")
        sb.append("Generated: $dateStr | $userName (+91 $userMobile)\n")
        sb.append("Filter: $typeFilter | Deposits: ₹${String.format("%.2f", totalDeposit)} | Withdrawals: ₹${String.format("%.2f", totalWithdraw)}\n\n")
        val sdf = SimpleDateFormat("dd/MM/yy HH:mm", Locale.US)
        for ((idx, txn) in filtered.withIndex()) {
            sb.append("${idx + 1}. [${txn.id}] ${sdf.format(Date(txn.timestamp))} | ${txn.type.title} | ₹${String.format("%.2f", txn.amount)} | ${txn.status.label}\n")
        }
        return sb.toString()
    }

    fun shareStatementFile(context: Context, file: File, title: String = "Share Account Statement") {
        val mime = if (file.name.endsWith(".pdf", true)) "application/pdf" else "text/csv"
        shareExportedFile(
            context,
            StatementExportResult(true, file.name, mime, cacheFile = file),
            title
        )
    }

    fun shareText(context: Context, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
