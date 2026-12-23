package com.voicepulse.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepulse.app.data.model.ChatRoom
import com.voicepulse.app.data.model.DirectThread
import com.voicepulse.app.data.model.GiftItem
import com.voicepulse.app.data.model.ModAction
import com.voicepulse.app.data.model.UserProfile
import com.voicepulse.app.data.model.WalletTransaction
import com.voicepulse.app.data.realtime.SocketSignalingClient
import com.voicepulse.app.data.repository.AppRepository
import com.voicepulse.app.webrtc.VoiceEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(
    private val repository: AppRepository,
    private val signalingClient: SocketSignalingClient,
    private val voiceEngine: VoiceEngine
) : ViewModel() {

    val isFirebaseBacked: Boolean = repository.isFirebaseBacked
    val currentUser: StateFlow<UserProfile?> = repository.currentUser
    val rooms: StateFlow<List<ChatRoom>> = repository.rooms
    val directoryUsers: StateFlow<List<UserProfile>> = repository.directoryUsers
    val dmThreads: StateFlow<List<DirectThread>> = repository.dmThreads
    val gifts: StateFlow<List<GiftItem>> = repository.gifts
    val transactions: StateFlow<List<WalletTransaction>> = repository.transactions
    val isVoiceConnected: StateFlow<Boolean> = voiceEngine.inVoiceSession
    val isMicMuted: StateFlow<Boolean> = voiceEngine.isMicMuted
    val socketConnected: StateFlow<Boolean> = signalingClient.connected

    private val _selectedCategory = MutableStateFlow("all")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setSearch(query: String) {
        _searchQuery.value = query
    }

    fun signInEmail(email: String, password: String) = viewModelScope.launch {
        repository.signInEmail(email, password)
            .onSuccess { showToast("مرحباً بك يا ${it.displayName}") }
            .onFailure { showToast(it.message ?: "تعذّر تسجيل الدخول") }
    }

    fun registerEmail(name: String, email: String, password: String) = viewModelScope.launch {
        repository.registerEmail(name, email, password)
            .onSuccess { showToast("تم إنشاء الحساب بنجاح") }
            .onFailure { showToast(it.message ?: "تعذّر إنشاء الحساب") }
    }

    fun signInDemo(displayName: String) = viewModelScope.launch {
        repository.signInDemo(displayName)
            .onSuccess { showToast("تم الدخول بالوضع التجريبي المحلي") }
            .onFailure { showToast(it.message ?: "تعذّر الدخول") }
    }

    fun signOut() = viewModelScope.launch {
        voiceEngine.stopVoiceSession()
        signalingClient.disconnect()
        repository.signOut()
    }

    fun updateProfile(name: String, status: String, bio: String) = viewModelScope.launch {
        repository.updateProfile(name, status, bio)
            .onSuccess { showToast("تم تحديث الملف الشخصي") }
            .onFailure { showToast(it.message ?: "فشل التحديث") }
    }

    fun toggleFriend(friendUid: String) = viewModelScope.launch {
        repository.toggleFriend(friendUid)
    }

    fun createRoom(title: String, category: String, description: String, onCreated: (String) -> Unit) =
        viewModelScope.launch {
            repository.createRoom(title, category, description)
                .onSuccess {
                    showToast("تم إنشاء الغرفة: ${it.title}")
                    onCreated(it.id)
                }
                .onFailure { showToast(it.message ?: "تعذّر إنشاء الغرفة") }
        }

    fun joinRoom(roomId: String, onReady: () -> Unit = {}) = viewModelScope.launch {
        repository.joinRoom(roomId)
            .onSuccess { onReady() }
            .onFailure { showToast(it.message ?: "لا يمكن دخول الغرفة") }
    }

    fun leaveRoom(roomId: String) = viewModelScope.launch {
        voiceEngine.stopVoiceSession()
        repository.leaveRoom(roomId)
    }

    fun sendRoomMessage(roomId: String, text: String) = viewModelScope.launch {
        repository.sendRoomMessage(roomId, text)
            .onFailure { showToast(it.message ?: "تعذّر إرسال الرسالة") }
    }

    fun onSeatClicked(roomId: String, seatIndex: Int) = viewModelScope.launch {
        val me = currentUser.value?.uid ?: return@launch
        val room = rooms.value.find { it.id == roomId } ?: return@launch
        val seat = room.seats.getOrNull(seatIndex) ?: return@launch
        if (seat.userId == me) {
            repository.leaveSeat(roomId)
            voiceEngine.stopVoiceSession()
            showToast("تم النزول من المايك")
        } else {
            repository.takeSeat(roomId, seatIndex)
                .onSuccess {
                    voiceEngine.startVoiceSession(roomId, initiallyMuted = me in room.mutedIds)
                    showToast("أنت الآن على المايك #${seatIndex + 1}")
                }
                .onFailure { showToast(it.message ?: "تعذّر الجلوس على المايك") }
        }
    }

    fun toggleMicMute(roomId: String) = viewModelScope.launch {
        val targetMute = !voiceEngine.isMicMuted.value
        repository.toggleSeatMute(roomId, targetMute)
            .onSuccess {
                voiceEngine.setMuted(targetMute)
                showToast(if (targetMute) "تم كتم المايك" else "المايك مفتوح الآن")
            }
            .onFailure { showToast(it.message ?: "تعذّر تغيير حالة المايك") }
    }

    fun toggleSeatLock(roomId: String, seatIndex: Int, locked: Boolean) = viewModelScope.launch {
        repository.setSeatLocked(roomId, seatIndex, locked)
            .onSuccess { showToast(if (locked) "تم قفل المقعد #${seatIndex + 1}" else "تم فتح المقعد #${seatIndex + 1}") }
            .onFailure { showToast(it.message ?: "تعذّر تعديل المقعد") }
    }

    fun openDm(peerUid: String, onOpened: (String) -> Unit) = viewModelScope.launch {
        repository.openDm(peerUid)
            .onSuccess { onOpened(it.id) }
            .onFailure { showToast(it.message ?: "تعذّر فتح المحادثة") }
    }

    fun sendDm(threadId: String, text: String) = viewModelScope.launch {
        repository.sendDm(threadId, text)
            .onFailure { showToast(it.message ?: "تعذّر إرسال الرسالة") }
    }

    fun sendGift(roomId: String, receiverId: String, giftId: String) = viewModelScope.launch {
        repository.sendGift(roomId, receiverId, giftId)
            .onSuccess { showToast("تم إرسال الهدية بنجاح!") }
            .onFailure { showToast(it.message ?: "تعذّر إرسال الهدية") }
    }

    fun claimDailyBonus() = viewModelScope.launch {
        repository.claimDailyBonus()
            .onSuccess { showToast("مبروك! حصلت على 100 عملة يومية") }
            .onFailure { showToast(it.message ?: "لا يمكن استلام المكافأة الآن") }
    }

    fun addDemoCoins(amount: Int) = viewModelScope.launch {
        repository.addDemoCoins(amount)
            .onSuccess { showToast("تمت إضافة $amount عملة (شحن تجريبي)") }
            .onFailure { showToast(it.message ?: "تعذّر الشحن") }
    }

    fun applyModeration(roomId: String, targetUid: String, action: ModAction, reason: String = "") =
        viewModelScope.launch {
            repository.applyModeration(roomId, targetUid, action, reason)
                .onSuccess { showToast("تم تنفيذ: ${action.labelAr}") }
                .onFailure { showToast(it.message ?: "فشل تنفيذ الإجراء") }
        }

    class Factory(
        private val repository: AppRepository,
        private val signalingClient: SocketSignalingClient,
        private val voiceEngine: VoiceEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(repository, signalingClient, voiceEngine) as T
        }
    }
}
