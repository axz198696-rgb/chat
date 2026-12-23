package com.voicepulse.app.data.repository

import com.voicepulse.app.data.model.ChatMessage
import com.voicepulse.app.data.model.ChatRoom
import com.voicepulse.app.data.model.DefaultCatalog
import com.voicepulse.app.data.model.DirectMessage
import com.voicepulse.app.data.model.DirectThread
import com.voicepulse.app.data.model.GiftItem
import com.voicepulse.app.data.model.MemberRole
import com.voicepulse.app.data.model.MessageType
import com.voicepulse.app.data.model.ModAction
import com.voicepulse.app.data.model.ModerationLog
import com.voicepulse.app.data.model.RoomMember
import com.voicepulse.app.data.model.UserProfile
import com.voicepulse.app.data.model.VoiceSeat
import com.voicepulse.app.data.model.WalletTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class DemoRepository : AppRepository {
    override val isFirebaseBacked: Boolean = false

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val sampleUsers = listOf(
        UserProfile("u_sara", "سارة", "متصلة الآن", "مهتمة بالدردشة والتقنية", coins = 1200),
        UserProfile("u_omar", "عمر", "متصل الآن", "لاعب ألعاب جماعية ومدير غرف", coins = 860),
        UserProfile("u_lina", "لينا", "مشغولة", "تصميم واجهات وتجربة مستخدم", coins = 640),
        UserProfile("u_youssef", "يوسف", "متصل الآن", "مطور أندرويد Kotlin & Compose", coins = 980)
    )

    private val _directoryUsers = MutableStateFlow(sampleUsers)
    override val directoryUsers: StateFlow<List<UserProfile>> = _directoryUsers.asStateFlow()

    private val _gifts = MutableStateFlow(DefaultCatalog.gifts)
    override val gifts: StateFlow<List<GiftItem>> = _gifts.asStateFlow()

    private val _transactions = MutableStateFlow(
        listOf(
            WalletTransaction("tx_welcome", "SIGNUP_BONUS", 500, "رصيد ترحيبي لحسابك", stamp())
        )
    )
    override val transactions: StateFlow<List<WalletTransaction>> = _transactions.asStateFlow()

    private val _rooms = MutableStateFlow(seedRooms())
    override val rooms: StateFlow<List<ChatRoom>> = _rooms.asStateFlow()

    private val _dmThreads = MutableStateFlow(
        listOf(
            DirectThread(
                id = "dm_u_sara",
                peerId = "u_sara",
                peerName = "سارة",
                peerStatus = "متصلة الآن",
                messages = listOf(
                    DirectMessage(
                        id = "dm_1",
                        threadId = "dm_u_sara",
                        senderId = "u_sara",
                        senderName = "سارة",
                        text = "أهلاً بك في نبض الصوت! ندعوك لغرفة الديوانية الليلة.",
                        createdAt = stamp()
                    )
                )
            )
        )
    )
    override val dmThreads: StateFlow<List<DirectThread>> = _dmThreads.asStateFlow()

    private var claimedDailyBonus = false

    override suspend fun signInEmail(email: String, password: String): Result<UserProfile> {
        if (email.isBlank() || password.length < 4) {
            return Result.failure(IllegalArgumentException("أدخل بريداً إلكترونياً وكلمة مرور صحيحة"))
        }
        val name = email.substringBefore("@").ifBlank { "عضو جديد" }
        return signInDemo(name)
    }

    override suspend fun registerEmail(
        displayName: String,
        email: String,
        password: String
    ): Result<UserProfile> {
        if (displayName.isBlank() || email.isBlank() || password.length < 6) {
            return Result.failure(IllegalArgumentException("تحقق من الاسم والبريد وكلمة المرور (6 أحرف على الأقل)"))
        }
        return signInDemo(displayName)
    }

    override suspend fun signInDemo(displayName: String): Result<UserProfile> {
        val cleanName = displayName.trim().ifBlank { "مستخدم جديد" }
        val user = UserProfile(
            uid = "u_me",
            displayName = cleanName,
            status = "متصل الآن",
            bio = "مستخدم في نبض الصوت",
            coins = 500,
            friendIds = listOf("u_sara")
        )
        _currentUser.value = user
        // Put current user as owner of the starter room they can moderate immediately
        _rooms.update { list ->
            list.mapIndexed { idx, room ->
                if (idx == 0) {
                    val members = (room.members.filterNot { it.uid == user.uid } +
                        RoomMember(user.uid, user.displayName, role = MemberRole.OWNER))
                    room.copy(ownerId = user.uid, members = members)
                } else room
            }
        }
        return Result.success(user)
    }

    override suspend fun signOut() {
        _currentUser.value = null
    }

    override suspend fun updateProfile(
        displayName: String,
        status: String,
        bio: String
    ): Result<UserProfile> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val updated = current.copy(
            displayName = displayName.trim().ifBlank { current.displayName },
            status = status.trim().ifBlank { current.status },
            bio = bio.trim()
        )
        _currentUser.value = updated
        return Result.success(updated)
    }

    override suspend fun toggleFriend(friendUid: String): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val newFriends = if (friendUid in current.friendIds) {
            current.friendIds - friendUid
        } else {
            current.friendIds + friendUid
        }
        _currentUser.value = current.copy(friendIds = newFriends)
        return Result.success(Unit)
    }

    override suspend fun createRoom(
        title: String,
        category: String,
        description: String
    ): Result<ChatRoom> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            return Result.failure(IllegalArgumentException("اسم الغرفة يجب أن يكون حرفين على الأقل"))
        }
        val room = ChatRoom(
            id = "room_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            category = category,
            description = description.trim(),
            ownerId = current.uid,
            members = listOf(RoomMember(current.uid, current.displayName, role = MemberRole.OWNER)),
            messages = listOf(
                ChatMessage(
                    id = "sys_${UUID.randomUUID().toString().take(6)}",
                    roomId = "",
                    senderId = "system",
                    senderName = "النظام",
                    type = MessageType.SYSTEM,
                    text = "تم إنشاء الغرفة بنجاح. مرحباً بالجميع!",
                    createdAt = stamp()
                )
            )
        )
        _rooms.update { listOf(room) + it }
        return Result.success(room)
    }

    override suspend fun joinRoom(roomId: String): Result<ChatRoom> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val target = _rooms.value.find { it.id == roomId }
            ?: return Result.failure(IllegalArgumentException("الغرفة غير موجودة"))
        if (current.uid in target.bannedIds) {
            return Result.failure(IllegalStateException("أنت محظور من دخول هذه الغرفة"))
        }
        if (target.members.none { it.uid == current.uid } && target.members.size >= target.maxMembers) {
            return Result.failure(IllegalStateException("الغرفة ممتلئة (الحد الأقصى ${target.maxMembers} شخص)"))
        }
        val updated = target.copy(
            members = if (target.members.any { it.uid == current.uid }) {
                target.members
            } else {
                target.members + RoomMember(
                    uid = current.uid,
                    displayName = current.displayName,
                    role = target.roleOf(current.uid),
                    isMuted = current.uid in target.mutedIds
                )
            }
        )
        replaceRoom(updated)
        return Result.success(updated)
    }

    override suspend fun leaveRoom(roomId: String) {
        val current = _currentUser.value ?: return
        _rooms.update { list ->
            list.map { room ->
                if (room.id != roomId) room
                else room.copy(
                    members = room.members.filterNot { it.uid == current.uid },
                    seats = room.seats.map { if (it.userId == current.uid) VoiceSeat(it.index, isLocked = it.isLocked) else it }
                )
            }
        }
    }

    override suspend fun sendRoomMessage(roomId: String, text: String): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.failure(IllegalArgumentException("الغرفة غير موجودة"))
        if (current.uid in room.mutedIds) {
            return Result.failure(IllegalStateException("تم كتمك في هذه الغرفة"))
        }
        val clean = text.trim()
        if (clean.isEmpty()) return Result.success(Unit)
        val msg = ChatMessage(
            id = "m_${UUID.randomUUID().toString().take(8)}",
            roomId = roomId,
            senderId = current.uid,
            senderName = current.displayName,
            senderRole = room.roleOf(current.uid),
            type = MessageType.TEXT,
            text = clean,
            createdAt = stamp()
        )
        replaceRoom(room.copy(messages = room.messages + msg))
        return Result.success(Unit)
    }

    override suspend fun takeSeat(roomId: String, seatIndex: Int): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.failure(IllegalArgumentException("الغرفة غير موجودة"))
        val seat = room.seats.getOrNull(seatIndex) ?: return Result.failure(IllegalArgumentException("مقعد غير صالح"))
        val isMod = room.roleOf(current.uid) != MemberRole.MEMBER
        if (seat.isLocked && !isMod) return Result.failure(IllegalStateException("هذا المقعد مقفل"))
        if (seat.userId != null && seat.userId != current.uid) return Result.failure(IllegalStateException("هذا المقعد مشغول"))

        val newSeats = room.seats.map {
            when {
                it.index == seatIndex -> it.copy(
                    userId = current.uid,
                    displayName = current.displayName,
                    isMuted = current.uid in room.mutedIds,
                    isSpeaking = current.uid !in room.mutedIds
                )
                it.userId == current.uid -> VoiceSeat(it.index, isLocked = it.isLocked)
                else -> it
            }
        }
        replaceRoom(room.copy(seats = newSeats))
        return Result.success(Unit)
    }

    override suspend fun leaveSeat(roomId: String): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.success(Unit)
        val newSeats = room.seats.map {
            if (it.userId == current.uid) VoiceSeat(it.index, isLocked = it.isLocked) else it
        }
        replaceRoom(room.copy(seats = newSeats))
        return Result.success(Unit)
    }

    override suspend fun toggleSeatMute(roomId: String, muted: Boolean): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.success(Unit)
        if (!muted && current.uid in room.mutedIds) {
            return Result.failure(IllegalStateException("لا يمكنك فك الكتم أثناء كتم المشرف لك"))
        }
        val newSeats = room.seats.map {
            if (it.userId == current.uid) it.copy(isMuted = muted, isSpeaking = !muted) else it
        }
        replaceRoom(room.copy(seats = newSeats))
        return Result.success(Unit)
    }

    override suspend fun setSeatLocked(roomId: String, seatIndex: Int, locked: Boolean): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.failure(IllegalArgumentException("الغرفة غير موجودة"))
        if (room.roleOf(current.uid) == MemberRole.MEMBER) {
            return Result.failure(IllegalStateException("يتطلب صلاحية مشرف"))
        }
        val newSeats = room.seats.map {
            if (it.index == seatIndex) {
                if (locked && it.userId != null && it.userId != room.ownerId) {
                    VoiceSeat(it.index, isLocked = true)
                } else {
                    it.copy(isLocked = locked)
                }
            } else it
        }
        val log = ModerationLog(
            id = "mod_${UUID.randomUUID().toString().take(6)}",
            actorName = current.displayName,
            action = if (locked) "قفل المقعد #${seatIndex + 1}" else "فتح المقعد #${seatIndex + 1}",
            targetId = "seat:${seatIndex + 1}",
            createdAt = stamp()
        )
        replaceRoom(room.copy(seats = newSeats, moderationLogs = listOf(log) + room.moderationLogs))
        return Result.success(Unit)
    }

    override suspend fun openDm(peerUid: String): Result<DirectThread> {
        val existing = _dmThreads.value.find { it.peerId == peerUid }
        if (existing != null) return Result.success(existing)
        val peer = _directoryUsers.value.find { it.uid == peerUid }
            ?: return Result.failure(IllegalArgumentException("المستخدم غير موجود"))
        val thread = DirectThread(
            id = "dm_$peerUid",
            peerId = peer.uid,
            peerName = peer.displayName,
            peerStatus = peer.status
        )
        _dmThreads.update { listOf(thread) + it }
        return Result.success(thread)
    }

    override suspend fun sendDm(threadId: String, text: String): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val clean = text.trim()
        if (clean.isEmpty()) return Result.success(Unit)
        val msg = DirectMessage(
            id = "dm_${UUID.randomUUID().toString().take(8)}",
            threadId = threadId,
            senderId = current.uid,
            senderName = current.displayName,
            text = clean,
            createdAt = stamp()
        )
        _dmThreads.update { list ->
            list.map { if (it.id == threadId) it.copy(messages = it.messages + msg) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun sendGift(roomId: String, receiverId: String, giftId: String): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.failure(IllegalArgumentException("الغرفة غير موجودة"))
        val gift = _gifts.value.find { it.id == giftId } ?: return Result.failure(IllegalArgumentException("الهدية غير موجودة"))
        if (current.coins < gift.cost) {
            return Result.failure(IllegalStateException("رصيدك غير كافٍ لإرسال ${gift.nameAr}"))
        }
        val receiverName = room.members.find { it.uid == receiverId }?.displayName
            ?: _directoryUsers.value.find { it.uid == receiverId }?.displayName
            ?: "عضو"
        _currentUser.value = current.copy(coins = current.coins - gift.cost)
        _transactions.update {
            listOf(
                WalletTransaction(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    type = "GIFT_SENT",
                    amount = -gift.cost,
                    note = "أرسلت ${gift.icon} ${gift.nameAr} إلى $receiverName",
                    createdAt = stamp()
                )
            ) + it
        }
        val event = ChatMessage(
            id = "gift_${UUID.randomUUID().toString().take(8)}",
            roomId = roomId,
            senderId = current.uid,
            senderName = current.displayName,
            senderRole = room.roleOf(current.uid),
            type = MessageType.GIFT,
            text = "${current.displayName} أرسل ${gift.icon} ${gift.nameAr} إلى $receiverName",
            gift = gift,
            receiverName = receiverName,
            createdAt = stamp()
        )
        replaceRoom(room.copy(messages = room.messages + event))
        return Result.success(Unit)
    }

    override suspend fun claimDailyBonus(): Result<Int> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        if (claimedDailyBonus) {
            return Result.failure(IllegalStateException("تم استلام المكافأة اليومية مسبقاً"))
        }
        claimedDailyBonus = true
        val newBalance = current.coins + 100
        _currentUser.value = current.copy(coins = newBalance)
        _transactions.update {
            listOf(
                WalletTransaction("tx_${UUID.randomUUID().toString().take(8)}", "DAILY_BONUS", 100, "مكافأة يومية", stamp())
            ) + it
        }
        return Result.success(newBalance)
    }

    override suspend fun addDemoCoins(amount: Int): Result<Int> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val newBalance = current.coins + amount
        _currentUser.value = current.copy(coins = newBalance)
        _transactions.update {
            listOf(
                WalletTransaction("tx_${UUID.randomUUID().toString().take(8)}", "TOP_UP_DEMO", amount, "شحن تجريبي للعملات", stamp())
            ) + it
        }
        return Result.success(newBalance)
    }

    override suspend fun applyModeration(
        roomId: String,
        targetUid: String,
        action: ModAction,
        reason: String
    ): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(IllegalStateException("سجّل الدخول أولاً"))
        val room = _rooms.value.find { it.id == roomId } ?: return Result.failure(IllegalArgumentException("الغرفة غير موجودة"))
        val actorRole = room.roleOf(current.uid)
        val targetRole = room.roleOf(targetUid)
        if (actorRole == MemberRole.MEMBER) return Result.failure(IllegalStateException("يتطلب صلاحية مشرف"))
        if (targetRole == MemberRole.OWNER) return Result.failure(IllegalStateException("لا يمكن تنفيذ إجراء على مالك الغرفة"))
        if ((action == ModAction.PROMOTE_MOD || action == ModAction.DEMOTE_MOD) && actorRole != MemberRole.OWNER) {
            return Result.failure(IllegalStateException("مالك الغرفة فقط يمكنه إدارة المشرفين"))
        }

        var updated = room
        when (action) {
            ModAction.PROMOTE_MOD -> updated = updated.copy(moderatorIds = (updated.moderatorIds + targetUid).distinct())
            ModAction.DEMOTE_MOD -> updated = updated.copy(moderatorIds = updated.moderatorIds - targetUid)
            ModAction.MUTE -> updated = updated.copy(
                mutedIds = (updated.mutedIds + targetUid).distinct(),
                seats = updated.seats.map { if (it.userId == targetUid) it.copy(isMuted = true, isSpeaking = false) else it }
            )
            ModAction.UNMUTE -> updated = updated.copy(mutedIds = updated.mutedIds - targetUid)
            ModAction.KICK -> updated = updated.copy(
                members = updated.members.filterNot { it.uid == targetUid },
                seats = updated.seats.map { if (it.userId == targetUid) VoiceSeat(it.index, isLocked = it.isLocked) else it }
            )
            ModAction.BAN -> updated = updated.copy(
                bannedIds = (updated.bannedIds + targetUid).distinct(),
                members = updated.members.filterNot { it.uid == targetUid },
                seats = updated.seats.map { if (it.userId == targetUid) VoiceSeat(it.index, isLocked = it.isLocked) else it }
            )
            ModAction.UNBAN -> updated = updated.copy(bannedIds = updated.bannedIds - targetUid)
        }
        updated = updated.copy(
            members = updated.members.map { m ->
                m.copy(role = updated.roleOf(m.uid), isMuted = m.uid in updated.mutedIds)
            },
            moderationLogs = listOf(
                ModerationLog(
                    id = "mod_${UUID.randomUUID().toString().take(6)}",
                    actorName = current.displayName,
                    action = action.labelAr,
                    targetId = targetUid,
                    reason = reason,
                    createdAt = stamp()
                )
            ) + updated.moderationLogs
        )
        replaceRoom(updated)
        return Result.success(Unit)
    }

    private fun replaceRoom(updated: ChatRoom) {
        _rooms.update { list -> list.map { if (it.id == updated.id) updated else it } }
    }

    private fun seedRooms(): List<ChatRoom> {
        val now = stamp()
        return listOf(
            ChatRoom(
                id = "room_diwaniya",
                title = "ديوانية العرب",
                category = "general",
                description = "غرفة دردشة نصية يومية للتعارف والنقاشات (حتى 25 شخص) — يمكنك تجربتها كمالك للغرفة",
                ownerId = "u_me",
                moderatorIds = listOf("u_sara"),
                maxMembers = 25,
                members = listOf(
                    RoomMember("u_sara", "سارة", role = MemberRole.MODERATOR),
                    RoomMember("u_omar", "عمر", role = MemberRole.MEMBER),
                    RoomMember("u_lina", "لينا", role = MemberRole.MEMBER)
                ),
                messages = listOf(
                    ChatMessage("m1", "room_diwaniya", "u_sara", "سارة", MemberRole.MODERATOR, MessageType.TEXT, "أهلاً بالجميع في الديوانية! الغرفة تتسع لـ 25 شخص.", createdAt = now),
                    ChatMessage("m2", "room_diwaniya", "u_omar", "عمر", MemberRole.MEMBER, MessageType.TEXT, "مساء النور، سعيد بتواجدي معكم!", createdAt = now)
                )
            ),
            ChatRoom(
                id = "room_gaming",
                title = "ملتقى الألعاب والبطولات",
                category = "gaming",
                description = "تنسيق فرق ومباريات وتحديات ليلية (حتى 25 شخص)",
                ownerId = "u_omar",
                maxMembers = 25,
                members = listOf(
                    RoomMember("u_omar", "عمر", role = MemberRole.OWNER),
                    RoomMember("u_youssef", "يوسف", role = MemberRole.MEMBER)
                ),
                messages = listOf(
                    ChatMessage("m3", "room_gaming", "u_omar", "عمر", MemberRole.OWNER, MessageType.TEXT, "مين جاهز لجولة الليلة؟", createdAt = now)
                )
            ),
            ChatRoom(
                id = "room_tech",
                title = "مقهى التقنية والمبرمجين",
                category = "tech",
                description = "نقاشات Android وKotlin وNode.js وFirebase (حتى 25 شخص)",
                ownerId = "u_youssef",
                maxMembers = 25,
                members = listOf(
                    RoomMember("u_youssef", "يوسف", role = MemberRole.OWNER),
                    RoomMember("u_lina", "لينا", role = MemberRole.MEMBER)
                ),
                messages = listOf(
                    ChatMessage("m4", "room_tech", "u_youssef", "يوسف", MemberRole.OWNER, MessageType.TEXT, "نرحب بأي سؤال عن Jetpack Compose أو Node.js!", createdAt = now)
                )
            ),
            ChatRoom(
                id = "room_full_demo",
                title = "مجلس المساء (تجربة غرفة ممتلئة)",
                category = "social",
                description = "مثال لغرفة وصلت للحد الأقصى 25 شخص لاختبار منع الدخول",
                ownerId = "demo_member_1",
                maxMembers = 25,
                members = (1..25).map { idx ->
                    RoomMember(
                        uid = "demo_member_$idx",
                        displayName = "عضو $idx",
                        role = if (idx == 1) MemberRole.OWNER else MemberRole.MEMBER
                    )
                },
                messages = listOf(
                    ChatMessage("m5", "room_full_demo", "demo_member_1", "عضو 1", MemberRole.OWNER, MessageType.TEXT, "اكتمل العدد 25/25 داخل الغرفة.", createdAt = now)
                )
            )
        )
    }

    private fun stamp(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
}
