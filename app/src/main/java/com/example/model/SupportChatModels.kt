package com.example.model

enum class ChatAttachmentType {
    NONE,
    PHOTO,
    PDF
}

data class SupportChatMessage(
    val id: String = "MSG-${System.currentTimeMillis()}",
    val userId: String = "",
    val userName: String = "Player",
    val userMobile: String = "",
    val sender: String = "user", // "user", "bot", "admin"
    val text: String = "",
    val attachmentType: ChatAttachmentType = ChatAttachmentType.NONE,
    val attachmentUri: String = "",
    val attachmentFileName: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
