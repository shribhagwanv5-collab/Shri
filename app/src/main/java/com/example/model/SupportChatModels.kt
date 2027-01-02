package com.example.model

import android.content.Context

enum class ChatAttachmentType {
    NONE,
    PHOTO,
    PDF,
    DOCUMENT
}

enum class SupportChatCategory(val key: String, val label: String) {
    DEPOSIT("DEPOSIT", "Deposit"),
    WITHDRAWAL("WITHDRAWAL", "Withdrawal"),
    NEW_ID("NEW_ID", "Game New ID"),
    OTHER("OTHER", "Other")
}

enum class SupportCallStatus {
    RINGING,
    ACCEPTED,
    DECLINED,
    BUSY_DND,
    ENDED,
    MISSED
}

data class SupportCallSession(
    val id: String = "CALL-${System.currentTimeMillis()}",
    val userMobile: String = "",
    val userName: String = "Player",
    val agentName: String = "Ravi",
    val category: String = SupportChatCategory.OTHER.key,
    val status: SupportCallStatus = SupportCallStatus.RINGING,
    val initiatedBy: String = "player", // "player" or "admin"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val answeredAt: Long = 0L,
    val endedAt: Long = 0L,
    val note: String = ""
)

data class SupportVoiceClip(
    val id: String = "CLIP-${System.currentTimeMillis()}",
    val callId: String = "",
    val sender: String = "player", // "player" or "admin"
    val senderName: String = "",
    val audioBase64: String = "",
    val durationMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val encoding: String = "m4a"
)

data class SupportCallSettings(
    val doNotDisturb: Boolean = false,
    val dndMessage: String = "Customer Care abhi Do Not Disturb (DND) mode me hai. Kripya live chat me message ya photo/PDF bhejein, hum turant reply karenge.",
    val updatedAt: Long = 0L,
    val updatedBy: String = "Admin"
)

data class SupportChatMessage(
    val id: String = "MSG-${System.currentTimeMillis()}",
    val userId: String = "",
    val userName: String = "Player",
    val userMobile: String = "",
    val sender: String = "user", // "user", "bot", "admin"
    val text: String = "",
    val category: String = SupportChatCategory.OTHER.key,
    val agentName: String = "",
    val attachmentType: ChatAttachmentType = ChatAttachmentType.NONE,
    val attachmentUri: String = "",
    val attachmentFileName: String = "",
    val attachmentMimeType: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

object SupportChatCatalog {
    val agentNames: List<String> = listOf(
        "Ravi",
        "Manoj",
        "Rahim",
        "Amit",
        "Shakshi",
        "Kuldeep",
        "Abhay",
        "Vandhana",
        "Puja",
        "Yogita"
    )

    private const val PREFS_NAME = "support_chat_prefs"
    private const val KEY_LAST_AGENT_INDEX = "last_agent_idx"

    fun assignNextAgent(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastIdx = prefs.getInt(KEY_LAST_AGENT_INDEX, -1)
        val nextIdx = (lastIdx + 1) % agentNames.size
        prefs.edit().putInt(KEY_LAST_AGENT_INDEX, nextIdx).apply()
        return agentNames[nextIdx]
    }

    fun formatAgentHandle(rawName: String?): String {
        val clean = rawName?.trim().orEmpty().ifBlank { agentNames.first() }
        return if (clean.endsWith(".l", ignoreCase = true)) clean else "$clean.l"
    }

    fun buildWelcomeGreeting(agentName: String, brandName: String = "51 Club"): String {
        val handle = formatAgentHandle(agentName)
        return "Welcome to $brandName\nI am $handle to assist you today. 🙋\n\nHappy to help you !! 😊"
    }

    fun categoryFromKey(raw: String?): SupportChatCategory {
        val normalized = raw?.trim()?.uppercase().orEmpty()
        return when (normalized) {
            SupportChatCategory.DEPOSIT.key -> SupportChatCategory.DEPOSIT
            SupportChatCategory.WITHDRAWAL.key -> SupportChatCategory.WITHDRAWAL
            SupportChatCategory.NEW_ID.key, "GAME NEW ID", "NEW ID", "GAME_NEW_ID" -> SupportChatCategory.NEW_ID
            else -> SupportChatCategory.OTHER
        }
    }
}
