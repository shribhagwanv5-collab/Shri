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
                            TransactionType.MOBILE_RECHARGE -> "Recharge"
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

    fun buildTransactionProofHash(txn: TransactionRecord): String {
        val raw = "${txn.id}|${txn.userMobile}|${String.format(Locale.US, "%.2f", txn.amount)}|${txn.timestamp}|${txn.status.name}|${txn.utrNumber}"
        return try {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            md.digest(raw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(16)
                .uppercase(Locale.US)
        } catch (_: Exception) {
            raw.hashCode().toUInt().toString(16).uppercase(Locale.US).padStart(8, '0')
        }
    }

    fun buildTransactionProofText(
        txn: TransactionRecord,
        playerName: String = txn.userName,
        playerId: String = "",
        merchantUpiId: String = "",
        currentWalletBalance: Double? = null,
        maskUpiForPlayer: Boolean = false
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date(txn.timestamp))
        val verifyCode = buildTransactionProofHash(txn)
        val statusLabel = when {
            txn.status == TransactionStatus.APPROVED && txn.type == TransactionType.DEPOSIT -> "SUCCESS (CREDITED)"
            txn.status == TransactionStatus.APPROVED -> "SUCCESS"
            txn.status == TransactionStatus.PENDING -> "PENDING VERIFICATION"
            else -> "FAILED / REJECTED"
        }
        return buildString {
            appendLine("51CLUB — OFFICIAL PAYMENT PROOF RECEIPT")
            appendLine("Transaction ID: ${txn.id}")
            appendLine("Verification Code: $verifyCode")
            appendLine("Player: ${playerName.ifBlank { "Player" }}${if (playerId.isNotBlank()) " (ID: $playerId)" else ""}")
            appendLine("Mobile: +91 ${txn.userMobile}")
            appendLine("Type: ${txn.type.title}")
            appendLine("Amount: ₹${String.format(Locale.US, "%.2f", txn.amount)}")
            appendLine("Status: $statusLabel")
            appendLine("Method: ${txn.paymentMethod.ifBlank { "UPI" }}")
            if (txn.utrNumber.isNotBlank()) appendLine("UTR / Ref No: ${txn.utrNumber}")
            val rawDest = txn.upiId.ifBlank { merchantUpiId }
            val dest = if (maskUpiForPlayer) UpiPaymentHelper.maskUpiIdLast4(rawDest) else rawDest
            if (dest.isNotBlank()) appendLine("UPI / Account: $dest")
            appendLine("Date & Time: $dateStr")
            if (currentWalletBalance != null) {
                appendLine("Current Wallet Balance: ₹${String.format(Locale.US, "%.2f", currentWalletBalance)}")
            }
            if (txn.agentRemark.isNotBlank()) {
                val safeRemark = if (maskUpiForPlayer) UpiPaymentHelper.maskUpiIdsInText(txn.agentRemark) else txn.agentRemark
                appendLine("Admin Note: $safeRemark")
            }
        }.trim()
    }

    fun generateAndSaveTransactionReceiptPdf(
        context: Context,
        txn: TransactionRecord,
        playerName: String = txn.userName,
        playerId: String = "",
        merchantUpiId: String = "",
        currentDepositBalance: Double? = null,
        currentTotalWalletBalance: Double? = null,
        maskUpiForPlayer: Boolean = false
    ): StatementExportResult {
        val safeTxnId = txn.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "TXN" }
        val dateTag = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "51CLUB_RECEIPT_${safeTxnId}_$dateTag.pdf"

        val pdfDocument = PdfDocument()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2f

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            val darkBgPaint = Paint().apply {
                color = AndroidColor.rgb(18, 22, 34)
                style = Paint.Style.FILL
            }
            val goldStrokePaint = Paint().apply {
                color = AndroidColor.rgb(218, 165, 32)
                style = Paint.Style.STROKE
                strokeWidth = 2.0f
            }
            val goldTitlePaint = Paint().apply {
                color = AndroidColor.rgb(245, 197, 66)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val whiteSubPaint = Paint().apply {
                color = AndroidColor.rgb(226, 232, 240)
                textSize = 10f
                isAntiAlias = true
            }
            val sectionHeaderPaint = Paint().apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val labelPaint = Paint().apply {
                color = AndroidColor.rgb(71, 85, 105)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val valuePaint = Paint().apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }
            val boldValuePaint = Paint().apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val dividerPaint = Paint().apply {
                color = AndroidColor.rgb(226, 232, 240)
                strokeWidth = 1.0f
            }
            val softBoxPaint = Paint().apply {
                color = AndroidColor.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }

            // Determine Status Colors & Headline
            val isRefundEntry = txn.id.startsWith("REF-", ignoreCase = true) ||
                txn.paymentMethod.contains("Refund", ignoreCase = true) ||
                txn.remarks.startsWith("REFUND:", ignoreCase = true)
            val (stampBg, stampBorder, stampTextColor, stampHeadline) = when {
                isRefundEntry -> listOf(
                    AndroidColor.rgb(224, 242, 254),
                    AndroidColor.rgb(3, 105, 161),
                    AndroidColor.rgb(3, 105, 161),
                    "REFUND CREDITED TO WALLET"
                )
                txn.status == TransactionStatus.APPROVED && txn.type == TransactionType.DEPOSIT -> listOf(
                    AndroidColor.rgb(220, 252, 231),
                    AndroidColor.rgb(21, 128, 61),
                    AndroidColor.rgb(21, 128, 61),
                    "PAYMENT SUCCESSFUL & CREDITED"
                )
                txn.status == TransactionStatus.APPROVED -> listOf(
                    AndroidColor.rgb(220, 252, 231),
                    AndroidColor.rgb(21, 128, 61),
                    AndroidColor.rgb(21, 128, 61),
                    "TRANSACTION SUCCESSFUL"
                )
                txn.status == TransactionStatus.PENDING -> listOf(
                    AndroidColor.rgb(254, 243, 199),
                    AndroidColor.rgb(180, 83, 9),
                    AndroidColor.rgb(180, 83, 9),
                    "PENDING VERIFICATION"
                )
                else -> listOf(
                    AndroidColor.rgb(254, 226, 226),
                    AndroidColor.rgb(185, 28, 28),
                    AndroidColor.rgb(185, 28, 28),
                    "PAYMENT FAILED / REJECTED"
                )
            }

            val dateFullFmt = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US)
            val generatedAt = dateFullFmt.format(Date())
            val txnDateText = dateFullFmt.format(Date(txn.timestamp))
            val verifyCode = buildTransactionProofHash(txn)

            // Outer Gold Page Frame
            canvas.drawRect(margin - 10f, margin - 10f, pageWidth - margin + 10f, pageHeight - margin + 10f, Paint().apply {
                color = AndroidColor.rgb(218, 165, 32)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            })

            var y = margin

            // 1. Header Banner
            canvas.drawRect(margin, y, pageWidth - margin, y + 78f, darkBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + 78f, goldStrokePaint)
            canvas.drawText("51CLUB — OFFICIAL PAYMENT PROOF RECEIPT", margin + 16f, y + 30f, goldTitlePaint)
            canvas.drawText("Verified Digital Transaction Certificate • Proof of Credit / Payout", margin + 16f, y + 48f, whiteSubPaint)
            canvas.drawText("Generated: $generatedAt   |   Verification Code: $verifyCode", margin + 16f, y + 64f, whiteSubPaint)
            y += 94f

            // 2. Status Stamp & Amount Hero Card
            val stampBgPaint = Paint().apply { color = stampBg as Int; style = Paint.Style.FILL }
            val stampStrokePaint = Paint().apply { color = stampBorder as Int; style = Paint.Style.STROKE; strokeWidth = 1.8f }
            val stampLabelPaint = Paint().apply {
                color = stampTextColor as Int
                textSize = 12.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val heroAmountPaint = Paint().apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + 86f, stampBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + 86f, stampStrokePaint)
            canvas.drawText("✓  $stampHeadline", margin + 18f, y + 26f, stampLabelPaint)
            val amtDisplay = "₹${String.format(Locale.US, "%.2f", txn.amount)}"
            canvas.drawText(amtDisplay, margin + 18f, y + 60f, heroAmountPaint)
            canvas.drawText(
                "${txn.type.title}  •  ${txn.paymentMethod.ifBlank { "51CLUB UPI" }}  •  $txnDateText",
                margin + 18f,
                y + 76f,
                valuePaint
            )
            // Right-side badge pill text
            val badgeTextPaint = Paint().apply {
                color = stampTextColor as Int
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("ID: ${txn.id.take(18)}", pageWidth - margin - 145f, y + 26f, badgeTextPaint)
            canvas.drawText("CODE: $verifyCode", pageWidth - margin - 145f, y + 42f, labelPaint)
            y += 102f

            // Helper to draw key-value table rows cleanly
            fun drawDetailRow(label: String, value: String, highlight: Boolean = false) {
                val safeVal = value.ifBlank { "—" }
                if (highlight) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + 24f, softBoxPaint)
                }
                canvas.drawText(label, margin + 14f, y + 16f, labelPaint)
                val maxChars = 54
                val clipped = if (safeVal.length > maxChars) safeVal.take(maxChars - 3) + "..." else safeVal
                canvas.drawText(clipped, margin + 185f, y + 16f, if (highlight) boldValuePaint else valuePaint)
                canvas.drawLine(margin, y + 24f, pageWidth - margin, y + 24f, dividerPaint)
                y += 24f
            }

            // 3. Player Account Details Section
            canvas.drawRect(margin, y, pageWidth - margin, y + 24f, darkBgPaint)
            canvas.drawText("PLAYER / ACCOUNT DETAILS", margin + 14f, y + 16f, Paint(whiteSubPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                color = AndroidColor.rgb(245, 197, 66)
            })
            y += 24f

            drawDetailRow("Player Name", playerName.ifBlank { txn.userName.ifBlank { "Player" } }, highlight = true)
            drawDetailRow("Mobile Number", "+91 ${txn.userMobile}")
            drawDetailRow("Merchant / Game ID", playerId.ifBlank { "—" }, highlight = true)
            if (currentDepositBalance != null) {
                drawDetailRow("Deposit Wallet Balance", "₹${String.format(Locale.US, "%.2f", currentDepositBalance)}")
            }
            if (currentTotalWalletBalance != null) {
                drawDetailRow("Total Wallet Balance", "₹${String.format(Locale.US, "%.2f", currentTotalWalletBalance)}", highlight = true)
            }
            y += 12f

            // 4. Transaction Verification Details Section
            canvas.drawRect(margin, y, pageWidth - margin, y + 24f, darkBgPaint)
            canvas.drawText("TRANSACTION VERIFICATION DETAILS", margin + 14f, y + 16f, Paint(whiteSubPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                color = AndroidColor.rgb(245, 197, 66)
            })
            y += 24f

            drawDetailRow("Transaction ID", txn.id, highlight = true)
            drawDetailRow("Transaction Type", txn.type.title)
            drawDetailRow("Final Status", when {
                isRefundEntry -> "REFUNDED (CREDITED)"
                txn.status == TransactionStatus.APPROVED -> "SUCCESS / APPROVED"
                txn.status == TransactionStatus.PENDING -> "PENDING"
                else -> "REJECTED / FAILED"
            }, highlight = true)
            drawDetailRow("Requested Amount", "₹${String.format(Locale.US, "%.2f", txn.amount)}")
            if (txn.gstCharge > 0.0) {
                drawDetailRow("Fee / GST Charge", "₹${String.format(Locale.US, "%.2f", txn.gstCharge)}")
            }
            val settledVal = if (txn.netPayout > 0.0) txn.netPayout else txn.amount
            drawDetailRow(
                "Credited / Settled Amount",
                if (txn.status == TransactionStatus.APPROVED || isRefundEntry) "₹${String.format(Locale.US, "%.2f", settledVal)}" else "—",
                highlight = true
            )
            drawDetailRow("Payment Method / Channel", txn.paymentMethod.ifBlank { "51CLUB UPI" })
            drawDetailRow("UTR / Bank Ref Number", txn.utrNumber.ifBlank { "—" }, highlight = true)
            val upiOrBank = when {
                txn.upiId.isNotBlank() -> if (maskUpiForPlayer) UpiPaymentHelper.maskUpiIdLast4(txn.upiId) else txn.upiId
                txn.bankAccountNumber.isNotBlank() -> "${txn.bankAccountNumber} (IFSC: ${txn.bankIfsc})"
                txn.type == TransactionType.DEPOSIT && merchantUpiId.isNotBlank() -> if (maskUpiForPlayer) UpiPaymentHelper.maskUpiIdLast4(merchantUpiId) else merchantUpiId
                else -> "—"
            }
            drawDetailRow("UPI ID / Bank Account", upiOrBank)
            drawDetailRow("Date & Time", txnDateText, highlight = true)
            if (txn.bankHolderName.isNotBlank()) {
                drawDetailRow("Account Holder", txn.bankHolderName)
            }
            if (txn.txnHash.isNotBlank()) {
                drawDetailRow("System Txn Hash", txn.txnHash)
            }
            drawDetailRow("Verification Proof Code", verifyCode, highlight = true)
            if (txn.remarks.isNotBlank()) {
                val safeTxnRemark = if (maskUpiForPlayer) UpiPaymentHelper.maskUpiIdsInText(txn.remarks) else txn.remarks
                drawDetailRow("Transaction Remark", safeTxnRemark)
            }
            if (txn.agentRemark.isNotBlank()) {
                val safeAgentRemark = if (maskUpiForPlayer) UpiPaymentHelper.maskUpiIdsInText(txn.agentRemark) else txn.agentRemark
                drawDetailRow("Admin / Agent Note", safeAgentRemark, highlight = true)
            }

            y += 14f

            // 5. Optional Attached Payment Screenshot Preview
            if (txn.receiptImageBase64.isNotBlank() && y < pageHeight - 180f) {
                val bmp = try {
                    ImageUtils.base64ToSampledBitmap(txn.receiptImageBase64, 420)
                } catch (_: Exception) {
                    null
                }
                if (bmp != null) {
                    canvas.drawText("ATTACHED PAYMENT SCREENSHOT:", margin, y + 12f, sectionHeaderPaint)
                    y += 18f
                    val maxImgW = contentWidth.coerceAtMost(220f)
                    val maxImgH = (pageHeight - y - 120f).coerceAtMost(140f)
                    val scale = minOf(maxImgW / bmp.width.toFloat(), maxImgH / bmp.height.toFloat()).coerceAtMost(1f)
                    val drawW = (bmp.width * scale).toInt().coerceAtLeast(1)
                    val drawH = (bmp.height * scale).toInt().coerceAtLeast(1)
                    val destRect = android.graphics.Rect(margin.toInt(), y.toInt(), margin.toInt() + drawW, y.toInt() + drawH)
                    canvas.drawBitmap(bmp, null, destRect, null)
                    canvas.drawRect(margin, y, margin + drawW, y + drawH, dividerPaint)
                    y += drawH + 14f
                }
            }

            // 6. Official Proof Disclaimer Box
            val noteTop = y.coerceAtMost(pageHeight - 118f)
            canvas.drawRect(margin, noteTop, pageWidth - margin, noteTop + 56f, softBoxPaint)
            canvas.drawRect(margin, noteTop, pageWidth - margin, noteTop + 56f, Paint(goldStrokePaint).apply { strokeWidth = 0.9f })
            val proofSummaryLine = if (txn.status == TransactionStatus.APPROVED && txn.type == TransactionType.DEPOSIT) {
                "OFFICIAL CONFIRMATION: Deposit of ₹${String.format(Locale.US, "%.2f", txn.amount)} (Txn: ${txn.id}) is marked SUCCESS & CREDITED"
            } else {
                "OFFICIAL CONFIRMATION: Record for ₹${String.format(Locale.US, "%.2f", txn.amount)} (Txn: ${txn.id}) — Status: ${txn.status.label.uppercase(Locale.US)}."
            }
            canvas.drawText(proofSummaryLine, margin + 12f, noteTop + 20f, Paint(boldValuePaint).apply { textSize = 8.8f })
            canvas.drawText(
                "in the 51CLUB ledger for +91 ${txn.userMobile}. Verification Code: $verifyCode.",
                margin + 12f,
                noteTop + 34f,
                Paint(valuePaint).apply { textSize = 8.6f }
            )
            canvas.drawText(
                "If balance still appears delayed, refresh wallet or share this PDF receipt with support.",
                margin + 12f,
                noteTop + 48f,
                Paint(labelPaint).apply { textSize = 8.2f }
            )

            // Footer
            canvas.drawLine(margin, pageHeight - 48f, pageWidth - margin, pageHeight - 48f, dividerPaint)
            canvas.drawText(
                "51CLUB • Official Digital Payment Proof • Verifiable Code: $verifyCode • Page 1 of 1",
                margin,
                pageHeight - 32f,
                labelPaint
            )

            pdfDocument.finishPage(page)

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
            try {
                val fallbackBytes = buildSimpleProofPdfBytes(
                    txn = txn,
                    playerName = playerName,
                    playerId = playerId,
                    merchantUpiId = merchantUpiId,
                    currentDepositBalance = currentDepositBalance,
                    currentTotalWalletBalance = currentTotalWalletBalance
                )
                val cacheFile = ensureCacheFile(context, fileName)
                cacheFile.writeBytes(fallbackBytes)
                val (downloadUri, locLabel) = saveBytesToDownloads(context, fileName, "application/pdf", fallbackBytes)
                StatementExportResult(
                    success = true,
                    fileName = fileName,
                    mimeType = "application/pdf",
                    cacheFile = cacheFile,
                    downloadUri = downloadUri,
                    savedLocationLabel = locLabel
                )
            } catch (fallbackErr: Exception) {
                fallbackErr.printStackTrace()
                StatementExportResult(
                    success = false,
                    fileName = fileName,
                    mimeType = "application/pdf",
                    errorMessage = e.message ?: fallbackErr.message ?: "Receipt PDF export error"
                )
            }
        } finally {
            try { pdfDocument.close() } catch (_: Exception) {}
        }
    }

    private fun buildSimpleProofPdfBytes(
        txn: TransactionRecord,
        playerName: String,
        playerId: String,
        merchantUpiId: String,
        currentDepositBalance: Double?,
        currentTotalWalletBalance: Double?
    ): ByteArray {
        val textLines = buildTransactionProofText(
            txn = txn,
            playerName = playerName,
            playerId = playerId,
            merchantUpiId = merchantUpiId,
            currentWalletBalance = currentTotalWalletBalance
        ).lines().toMutableList()
        if (currentDepositBalance != null) {
            textLines.add("Current Deposit Balance: Rs. ${String.format(Locale.US, "%.2f", currentDepositBalance)}")
        }
        textLines.add("")
        textLines.add("Generated: ${SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date())}")
        textLines.add("If balance appears delayed, refresh wallet or share this PDF proof with support.")

        fun pdfEscape(raw: String): String = raw
            .replace("₹", "Rs. ")
            .replace("—", "-")
            .replace("•", "|")
            .filter { it.code in 32..126 }
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")

        val streamContent = buildString {
            append("BT\n/F1 12 Tf\n50 780 Td\n16 TL\n")
            textLines.forEachIndexed { idx, line ->
                val prefix = if (idx == 0) "/F1 14 Tf\n" else if (idx == 1) "/F1 10.5 Tf\n" else ""
                append(prefix)
                append("(${pdfEscape(line)}) Tj T*\n")
            }
            append("ET\n")
        }.toByteArray(Charsets.US_ASCII)

        val out = java.io.ByteArrayOutputStream()
        val offsets = mutableListOf(0)
        fun writeObj(id: Int, body: ByteArray) {
            offsets.add(out.size())
            out.write("$id 0 obj\n".toByteArray(Charsets.US_ASCII))
            out.write(body)
            out.write("\nendobj\n".toByteArray(Charsets.US_ASCII))
        }
        out.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
        writeObj(1, "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(Charsets.US_ASCII))
        writeObj(2, "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".toByteArray(Charsets.US_ASCII))
        writeObj(3, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>".toByteArray(Charsets.US_ASCII))
        writeObj(4, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>".toByteArray(Charsets.US_ASCII))
        val contentHeader = "<< /Length ${streamContent.size} >>\nstream\n".toByteArray(Charsets.US_ASCII)
        val contentFooter = "\nendstream".toByteArray(Charsets.US_ASCII)
        val contentBody = java.io.ByteArrayOutputStream().apply {
            write(contentHeader)
            write(streamContent)
            write(contentFooter)
        }.toByteArray()
        writeObj(5, contentBody)

        val xrefStart = out.size()
        out.write("xref\n0 ${offsets.size}\n".toByteArray(Charsets.US_ASCII))
        out.write("0000000000 65535 f \n".toByteArray(Charsets.US_ASCII))
        for (i in 1 until offsets.size) {
            out.write(String.format(Locale.US, "%010d 00000 n \n", offsets[i]).toByteArray(Charsets.US_ASCII))
        }
        out.write("trailer\n<< /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n".toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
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
