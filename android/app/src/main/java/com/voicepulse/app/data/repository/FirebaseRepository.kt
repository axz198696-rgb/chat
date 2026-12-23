package com.voicepulse.app.data.repository

import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.voicepulse.app.data.model.ChatRoom
import com.voicepulse.app.data.model.DefaultCatalog
import com.voicepulse.app.data.model.DirectThread
import com.voicepulse.app.data.model.GiftItem
import com.voicepulse.app.data.model.ModAction
import com.voicepulse.app.data.model.UserProfile
import com.voicepulse.app.data.model.WalletTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Production Firebase Auth + Firestore repository.
 * Activated automatically by VoicePulseApp once android/app/google-services.json is present.
 * Note: Sensitive wallet transfers & moderation audit logs are enforced server-side via Node.js/Admin SDK
 * matching firebase/firestore.rules.
 */
class FirebaseRepository : AppRepository {
    override val isFirebaseBacked: Boolean = true

    private val auth get() = Firebase.auth
    private val db get() = Firebase.firestore

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _rooms = MutableStateFlow<List<ChatRoom>>(emptyList())
    override val rooms: StateFlow<List<ChatRoom>> = _rooms.asStateFlow()

    private val _directoryUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    override val directoryUsers: StateFlow<List<UserProfile>> = _directoryUsers.asStateFlow()

    private val _dmThreads = MutableStateFlow<List<DirectThread>>(emptyList())
    override val dmThreads: StateFlow<List<DirectThread>> = _dmThreads.asStateFlow()

    private val _gifts = MutableStateFlow(DefaultCatalog.gifts)
    override val gifts: StateFlow<List<GiftItem>> = _gifts.asStateFlow()

    private val _transactions = MutableStateFlow<List<WalletTransaction>>(emptyList())
    override val transactions: StateFlow<List<WalletTransaction>> = _transactions.asStateFlow()

    override suspend fun signInEmail(email: String, password: String): Result<UserProfile> = runCatching {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: error("Missing Firebase uid")
        val doc = db.collection("users").document(uid).get().await()
        val profile = UserProfile(
            uid = uid,
            displayName = doc.getString("displayName") ?: email.substringBefore("@"),
            status = doc.getString("status") ?: "متصل الآن",
            bio = doc.getString("bio") ?: "",
            avatarUrl = doc.getString("avatarUrl") ?: "",
            coins = (doc.getLong("coins") ?: 500L).toInt()
        )
        _currentUser.value = profile
        profile
    }

    override suspend fun registerEmail(
        displayName: String,
        email: String,
        password: String
    ): Result<UserProfile> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: error("Missing Firebase uid")
        val payload = mapOf(
            "displayName" to displayName.trim(),
            "status" to "متصل الآن",
            "bio" to "",
            "avatarUrl" to "",
            "coins" to 500,
            "role" to "USER",
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("users").document(uid).set(payload).await()
        val profile = UserProfile(uid = uid, displayName = displayName.trim(), coins = 500)
        _currentUser.value = profile
        profile
    }

    override suspend fun signInDemo(displayName: String): Result<UserProfile> =
        Result.failure(UnsupportedOperationException("استخدم البريد وكلمة المرور عند تفعيل Firebase"))

    override suspend fun signOut() {
        auth.signOut()
        _currentUser.value = null
    }

    override suspend fun updateProfile(displayName: String, status: String, bio: String): Result<UserProfile> =
        runCatching {
            val uid = auth.currentUser?.uid ?: error("Not signed in")
            db.collection("users").document(uid)
                .update(mapOf("displayName" to displayName.trim(), "status" to status.trim(), "bio" to bio.trim()))
                .await()
            val updated = _currentUser.value!!.copy(
                displayName = displayName.trim(),
                status = status.trim(),
                bio = bio.trim()
            )
            _currentUser.value = updated
            updated
        }

    override suspend fun toggleFriend(friendUid: String): Result<Unit> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val ref = db.collection("users").document(uid).collection("friends").document(friendUid)
        if (ref.get().await().exists()) ref.delete().await() else ref.set(mapOf("addedAt" to FieldValue.serverTimestamp())).await()
    }

    override suspend fun createRoom(title: String, category: String, description: String): Result<ChatRoom> =
        runCatching {
            val uid = auth.currentUser?.uid ?: error("Not signed in")
            val docRef = db.collection("rooms").document()
            docRef.set(
                mapOf(
                    "title" to title.trim(),
                    "category" to category,
                    "description" to description.trim(),
                    "ownerId" to uid,
                    "moderatorIds" to emptyList<String>(),
                    "mutedIds" to emptyList<String>(),
                    "bannedIds" to emptyList<String>(),
                    "maxMembers" to 25,
                    "activeCount" to 1,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            ChatRoom(id = docRef.id, title = title.trim(), category = category, description = description.trim(), ownerId = uid, maxMembers = 25)
        }

    override suspend fun joinRoom(roomId: String): Result<ChatRoom> =
        Result.failure(UnsupportedOperationException("اربط الغرفة بخادم Socket.IO للاستماع الحي"))

    override suspend fun leaveRoom(roomId: String) = Unit

    override suspend fun sendRoomMessage(roomId: String, text: String): Result<Unit> = runCatching {
        val user = _currentUser.value ?: error("Not signed in")
        db.collection("rooms").document(roomId).collection("messages").add(
            mapOf(
                "senderId" to user.uid,
                "senderName" to user.displayName,
                "text" to text.trim(),
                "type" to "TEXT",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun takeSeat(roomId: String, seatIndex: Int): Result<Unit> =
        Result.failure(UnsupportedOperationException("استخدم SocketSignalingClient لإدارة مقاعد المايك"))

    override suspend fun leaveSeat(roomId: String): Result<Unit> = Result.success(Unit)
    override suspend fun toggleSeatMute(roomId: String, muted: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun setSeatLocked(roomId: String, seatIndex: Int, locked: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException("استخدم SocketSignalingClient لقفل المقاعد"))

    override suspend fun openDm(peerUid: String): Result<DirectThread> =
        Result.failure(UnsupportedOperationException("استخدم SocketSignalingClient للمحادثات الخاصة الحية"))

    override suspend fun sendDm(threadId: String, text: String): Result<Unit> = runCatching {
        val user = _currentUser.value ?: error("Not signed in")
        db.collection("dm_threads").document(threadId).collection("messages").add(
            mapOf("senderId" to user.uid, "text" to text.trim(), "createdAt" to FieldValue.serverTimestamp())
        ).await()
    }

    override suspend fun sendGift(roomId: String, receiverId: String, giftId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("تحويل الهدايا يتم عبر خادم Node.js الموثوق لحماية الرصيد"))

    override suspend fun claimDailyBonus(): Result<Int> =
        Result.failure(UnsupportedOperationException("المكافأة اليومية تُدار عبر خادم Node.js الموثوق"))

    override suspend fun addDemoCoins(amount: Int): Result<Int> =
        Result.failure(UnsupportedOperationException("الشحن التجريبي غير متاح في وضع Firebase"))

    override suspend fun applyModeration(
        roomId: String,
        targetUid: String,
        action: ModAction,
        reason: String
    ): Result<Unit> =
        Result.failure(UnsupportedOperationException("إجراءات الإشراف تُنفّذ عبر خادم Node.js الموثوق"))
}
