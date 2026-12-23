package com.voicepulse.app.data.model

enum class MemberRole(val labelAr: String) {
    OWNER("مالك"),
    MODERATOR("مشرف"),
    MEMBER("عضو")
}

enum class MessageType {
    TEXT,
    GIFT,
    SYSTEM
}

enum class ModAction(val labelAr: String) {
    PROMOTE_MOD("ترقية لمشرف"),
    DEMOTE_MOD("إزالة إشراف"),
    MUTE("كتم"),
    UNMUTE("فك الكتم"),
    KICK("طرد"),
    BAN("حظر"),
    UNBAN("فك الحظر"),
    REMOVE_SEAT("إنزال من المايك")
}

data class UserProfile(
    val uid: String,
    val displayName: String,
    val status: String = "متصل الآن",
    val bio: String = "",
    val avatarUrl: String = "",
    val coins: Int = 500,
    val friendIds: List<String> = emptyList(),
    val isOnline: Boolean = true
)

data class RoomMember(
    val uid: String,
    val displayName: String,
    val avatarUrl: String = "",
    val role: MemberRole = MemberRole.MEMBER,
    val isMuted: Boolean = false
)

data class VoiceSeat(
    val index: Int,
    val userId: String? = null,
    val displayName: String? = null,
    val avatarUrl: String = "",
    val isMuted: Boolean = false,
    val isLocked: Boolean = false,
    val isSpeaking: Boolean = false
)

data class GiftItem(
    val id: String,
    val name: String,
    val nameAr: String,
    val icon: String,
    val cost: Int,
    val tier: String
)

data class ChatMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderRole: MemberRole = MemberRole.MEMBER,
    val type: MessageType = MessageType.TEXT,
    val text: String,
    val gift: GiftItem? = null,
    val receiverName: String? = null,
    val createdAt: String = ""
)

data class ModerationLog(
    val id: String,
    val actorName: String,
    val action: String,
    val targetId: String,
    val reason: String = "",
    val createdAt: String = ""
)

data class ChatRoom(
    val id: String,
    val title: String,
    val category: String,
    val description: String = "",
    val ownerId: String,
    val moderatorIds: List<String> = emptyList(),
    val mutedIds: List<String> = emptyList(),
    val bannedIds: List<String> = emptyList(),
    val members: List<RoomMember> = emptyList(),
    val seats: List<VoiceSeat> = List(8) { VoiceSeat(index = it) },
    val messages: List<ChatMessage> = emptyList(),
    val moderationLogs: List<ModerationLog> = emptyList()
) {
    val activeCount: Int get() = members.size
    val speakersCount: Int get() = seats.count { it.userId != null }

    fun roleOf(uid: String): MemberRole = when {
        uid == ownerId -> MemberRole.OWNER
        uid in moderatorIds -> MemberRole.MODERATOR
        else -> MemberRole.MEMBER
    }
}

data class DirectMessage(
    val id: String,
    val threadId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val createdAt: String = ""
)

data class DirectThread(
    val id: String,
    val peerId: String,
    val peerName: String,
    val peerStatus: String = "متصل الآن",
    val messages: List<DirectMessage> = emptyList()
) {
    val lastMessage: DirectMessage? get() = messages.lastOrNull()
}

data class WalletTransaction(
    val id: String,
    val type: String,
    val amount: Int,
    val note: String,
    val createdAt: String = ""
)

object DefaultCatalog {
    val gifts = listOf(
        GiftItem("rose", "Rose", "وردة", "🌹", 10, "common"),
        GiftItem("coffee", "Arabic Coffee", "قهوة عربية", "☕", 25, "common"),
        GiftItem("heart", "Spark Heart", "قلب متألق", "💖", 50, "rare"),
        GiftItem("mic_gold", "Golden Mic", "مايك ذهبي", "🎤", 120, "rare"),
        GiftItem("crown", "Royal Crown", "تاج ملكي", "👑", 300, "epic"),
        GiftItem("rocket", "Star Rocket", "صاروخ النجوم", "🚀", 500, "legendary")
    )

    val categories = listOf(
        "all" to "الكل",
        "voice" to "صوتيات",
        "general" to "عام",
        "gaming" to "ألعاب",
        "music" to "موسيقى",
        "tech" to "تقنية"
    )
}
