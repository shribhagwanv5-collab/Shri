package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.model.ChatAttachmentType
import com.example.model.SupportChatMessage
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ChatAttachmentPayload(
    val type: ChatAttachmentType,
    val encodedUri: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

object ChatAttachmentHelper {
    const val MAX_CLOUD_FILE_BYTES = 650_000L

    val DOCUMENT_MIME_TYPES: Array<String> = arrayOf(
        "application/pdf",
        "text/plain",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "image/*",
        "*/*"
    )

    fun queryDisplayName(context: Context, uri: Uri, fallback: String): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)?.trim()
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
            fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun resolveMimeType(context: Context, uri: Uri, fileName: String): String {
        val fromResolver = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (!fromResolver.isNullOrBlank()) return fromResolver
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isNotBlank()) {
            val fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (!fromMap.isNullOrBlank()) return fromMap
        }
        return when {
            fileName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            fileName.endsWith(".txt", ignoreCase = true) -> "text/plain"
            fileName.endsWith(".doc", ignoreCase = true) -> "application/msword"
            fileName.endsWith(".docx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            fileName.endsWith(".jpg", ignoreCase = true) || fileName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
            fileName.endsWith(".png", ignoreCase = true) -> "image/png"
            else -> "application/octet-stream"
        }
    }

    suspend fun readPhotoAttachment(context: Context, uri: Uri): ChatAttachmentPayload? = withContext(Dispatchers.IO) {
        val name = queryDisplayName(context, uri, "Photo_${System.currentTimeMillis() % 10000}.jpg")
        val b64 = ImageUtils.uriToBase64(context, uri) ?: return@withContext null
        ChatAttachmentPayload(
            type = ChatAttachmentType.PHOTO,
            encodedUri = b64,
            fileName = name,
            mimeType = "image/jpeg",
            sizeBytes = b64.length.toLong()
        )
    }

    suspend fun readDocumentAttachment(context: Context, uri: Uri): Result<ChatAttachmentPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val fallbackName = "Document_${System.currentTimeMillis() % 10000}"
            val fileName = queryDisplayName(context, uri, fallbackName)
            val mimeType = resolveMimeType(context, uri, fileName)

            // If user picked an image through the file picker, compress cleanly via ImageUtils
            if (mimeType.startsWith("image/")) {
                val b64 = ImageUtils.uriToBase64(context, uri)
                    ?: throw IllegalStateException("Photo read nahi ho payi.")
                return@runCatching ChatAttachmentPayload(
                    type = ChatAttachmentType.PHOTO,
                    encodedUri = b64,
                    fileName = fileName,
                    mimeType = "image/jpeg",
                    sizeBytes = b64.length.toLong()
                )
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_CLOUD_FILE_BYTES) {
                        throw IllegalArgumentException("File max 650 KB allowed for instant cloud chat.")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: throw IllegalStateException("File open nahi ho payi.")

            if (bytes.isEmpty()) {
                throw IllegalArgumentException("Selected file empty hai.")
            }

            val type = if (mimeType.equals("application/pdf", ignoreCase = true) || fileName.endsWith(".pdf", ignoreCase = true)) {
                ChatAttachmentType.PDF
            } else {
                ChatAttachmentType.DOCUMENT
            }

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val encoded = "data:$mimeType;base64,$b64"
            ChatAttachmentPayload(
                type = type,
                encodedUri = encoded,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong()
            )
        }
    }

    fun openChatAttachment(context: Context, msg: SupportChatMessage) {
        val rawUri = msg.attachmentUri.trim()
        if (rawUri.isBlank()) {
            Toast.makeText(context, "Attachment unavailable.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val safeName = sanitizeFileName(
                msg.attachmentFileName.ifBlank {
                    if (msg.attachmentType == ChatAttachmentType.PDF) "Document.pdf" else "Attachment"
                }
            )
            if (rawUri.startsWith("data:") && rawUri.contains(";base64,")) {
                val header = rawUri.substringBefore(";base64,")
                val mimeFromHeader = header.removePrefix("data:").ifBlank { "" }
                val base64Part = rawUri.substringAfter(";base64,")
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                val outDir = File(context.cacheDir, "chat_docs").apply { mkdirs() }
                val outFile = File(outDir, "${msg.id.hashCode().toUInt()}_$safeName")
                FileOutputStream(outFile).use { it.write(bytes) }
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val mime = msg.attachmentMimeType.ifBlank {
                    mimeFromHeader.ifBlank {
                        if (msg.attachmentType == ChatAttachmentType.PDF) "application/pdf" else "*/*"
                    }
                }
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                val parsed = Uri.parse(rawUri)
                val mime = msg.attachmentMimeType.ifBlank {
                    if (msg.attachmentType == ChatAttachmentType.PDF) "application/pdf" else "*/*"
                }
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(parsed, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        } catch (_: Exception) {
            Toast.makeText(context, "Is file ko open karne ke liye viewer app install karein.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.ifBlank { "attachment.bin" }
    }
}

@Composable
fun ChatDocumentAttachmentCard(
    msg: SupportChatMessage,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPdf = msg.attachmentType == ChatAttachmentType.PDF || msg.attachmentFileName.endsWith(".pdf", ignoreCase = true)
    val accent = if (isPdf) NeonRed else GoldLight
    val displayName = msg.attachmentFileName.ifBlank { if (isPdf) "Document.pdf" else "Attached_File" }

    Surface(
        color = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                contentDescription = if (isPdf) "PDF Document" else "Document Attachment",
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isPdf) "PDF • Tap to Open" else "Document / File • Tap to Open",
                    color = TextSecondary,
                    fontSize = 9.5.sp
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = "Open Attachment",
                tint = GoldPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
