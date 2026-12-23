package com.voicepulse.app.data.repository

import com.voicepulse.app.data.model.ChatRoom
import com.voicepulse.app.data.model.DirectThread
import com.voicepulse.app.data.model.GiftItem
import com.voicepulse.app.data.model.ModAction
import com.voicepulse.app.data.model.UserProfile
import com.voicepulse.app.data.model.WalletTransaction
import kotlinx.coroutines.flow.StateFlow

interface AppRepository {
    val isFirebaseBacked: Boolean
    val currentUser: StateFlow<UserProfile?>
    val rooms: StateFlow<List<ChatRoom>>
    val directoryUsers: StateFlow<List<UserProfile>>
    val dmThreads: StateFlow<List<DirectThread>>
    val gifts: StateFlow<List<GiftItem>>
    val transactions: StateFlow<List<WalletTransaction>>

    suspend fun signInEmail(email: String, password: String): Result<UserProfile>
    suspend fun registerEmail(displayName: String, email: String, password: String): Result<UserProfile>
    suspend fun signInDemo(displayName: String): Result<UserProfile>
    suspend fun signOut()

    suspend fun updateProfile(displayName: String, status: String, bio: String): Result<UserProfile>
    suspend fun toggleFriend(friendUid: String): Result<Unit>

    suspend fun createRoom(title: String, category: String, description: String): Result<ChatRoom>
    suspend fun joinRoom(roomId: String): Result<ChatRoom>
    suspend fun leaveRoom(roomId: String)
    suspend fun sendRoomMessage(roomId: String, text: String): Result<Unit>

    suspend fun takeSeat(roomId: String, seatIndex: Int): Result<Unit>
    suspend fun leaveSeat(roomId: String): Result<Unit>
    suspend fun toggleSeatMute(roomId: String, muted: Boolean): Result<Unit>
    suspend fun setSeatLocked(roomId: String, seatIndex: Int, locked: Boolean): Result<Unit>

    suspend fun openDm(peerUid: String): Result<DirectThread>
    suspend fun sendDm(threadId: String, text: String): Result<Unit>

    suspend fun sendGift(roomId: String, receiverId: String, giftId: String): Result<Unit>
    suspend fun claimDailyBonus(): Result<Int>
    suspend fun addDemoCoins(amount: Int): Result<Int>

    suspend fun applyModeration(
        roomId: String,
        targetUid: String,
        action: ModAction,
        reason: String = ""
    ): Result<Unit>
}
