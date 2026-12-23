package com.voicepulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepulse.app.data.model.ChatMessage
import com.voicepulse.app.data.model.ChatRoom
import com.voicepulse.app.data.model.GiftItem
import com.voicepulse.app.data.model.MemberRole
import com.voicepulse.app.data.model.MessageType
import com.voicepulse.app.ui.components.RoleBadge
import com.voicepulse.app.ui.components.VoiceSeatCard
import com.voicepulse.app.ui.theme.AccentCyan
import com.voicepulse.app.ui.theme.AccentDanger
import com.voicepulse.app.ui.theme.AccentEmerald
import com.voicepulse.app.ui.theme.AccentGold
import com.voicepulse.app.ui.theme.AccentPurple
import com.voicepulse.app.ui.theme.MidnightBg
import com.voicepulse.app.ui.theme.SurfaceCard
import com.voicepulse.app.ui.theme.SurfaceElevated
import com.voicepulse.app.ui.theme.TextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceChatRoomScreen(
    room: ChatRoom,
    currentUserId: String,
    userCoins: Int,
    gifts: List<GiftItem>,
    isMicMuted: Boolean,
    onBack: () -> Unit,
    onSeatClicked: (Int) -> Unit,
    onToggleMicMute: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendGift: (receiverId: String, giftId: String) -> Unit,
    onOpenModeration: () -> Unit
) {
    var messageInput by remember { mutableStateOf("") }
    var showGiftSheet by remember { mutableStateOf(false) }

    val myRole = room.roleOf(currentUserId)
    val isSeated = room.seats.any { it.userId == currentUserId }
    val isMod = myRole != MemberRole.MEMBER

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceCard),
                title = {
                    Column {
                        Text(room.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${room.activeCount} متصل • ${room.speakersCount}/8 على المايك", style = MaterialTheme.typography.labelSmall, color = AccentEmerald)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (isMod) {
                        IconButton(onClick = onOpenModeration) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "الإشراف", tint = AccentGold)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            // 8 Mic Seats Grid (2 rows x 4 columns)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in 0 until 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            for (col in 0 until 4) {
                                val seat = room.seats[row * 4 + col]
                                VoiceSeatCard(
                                    seat = seat,
                                    isMe = seat.userId == currentUserId,
                                    onClick = { onSeatClicked(seat.index) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            // Chat Messages Stream
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(room.messages, key = { it.id }) { msg ->
                    RoomMessageRow(msg = msg, isMe = msg.senderId == currentUserId)
                }
            }

            // Bottom composer & voice/gift bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isSeated) {
                    IconButton(
                        onClick = onToggleMicMute,
                        modifier = Modifier.background(
                            if (isMicMuted) AccentDanger.copy(alpha = 0.2f) else AccentEmerald.copy(alpha = 0.2f),
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Icon(
                            imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "حالة المايك",
                            tint = if (isMicMuted) AccentDanger else AccentEmerald
                        )
                    }
                }

                IconButton(
                    onClick = { showGiftSheet = true },
                    modifier = Modifier.background(AccentGold.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = "إرسال هدية", tint = AccentGold)
                }

                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    placeholder = {
                        Text(if (currentUserId in room.mutedIds) "أنت مكتوم في هذه الغرفة" else "اكتب رسالة...")
                    },
                    enabled = currentUserId !in room.mutedIds,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = {
                        if (messageInput.isNotBlank()) {
                            onSendMessage(messageInput)
                            messageInput = ""
                        }
                    },
                    modifier = Modifier.background(AccentPurple, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", tint = Color.White)
                }
            }
        }
    }

    if (showGiftSheet) {
        val recipients = room.members.filter { it.uid != currentUserId }
        var selectedReceiver by remember { mutableStateOf(recipients.firstOrNull()?.uid ?: "") }

        ModalBottomSheet(onDismissRequest = { showGiftSheet = false }, containerColor = SurfaceCard) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("إرسال هدية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("🪙 $userCoins", color = AccentGold, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                if (recipients.isEmpty()) {
                    Text("لا يوجد أعضاء آخرون داخل الغرفة حالياً.", color = TextMuted)
                } else {
                    Text("اختر المستلم:", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recipients, key = { it.uid }) { member ->
                            FilterChip(
                                selected = selectedReceiver == member.uid,
                                onClick = { selectedReceiver = member.uid },
                                label = { Text(member.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(gifts, key = { it.id }) { gift ->
                            Column(
                                modifier = Modifier
                                    .width(96.dp)
                                    .background(SurfaceElevated, RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (selectedReceiver.isNotBlank()) {
                                            onSendGift(selectedReceiver, gift.id)
                                            showGiftSheet = false
                                        }
                                    }
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(gift.icon, fontSize = 28.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(gift.nameAr, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                Text("🪙 ${gift.cost}", style = MaterialTheme.typography.labelSmall, color = AccentGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun RoomMessageRow(msg: ChatMessage, isMe: Boolean) {
    when (msg.type) {
        MessageType.GIFT -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(AccentGold.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            Text(msg.text, color = AccentGold, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
        }
        MessageType.SYSTEM -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(msg.text, color = TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        MessageType.TEXT -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isMe) AccentPurple.copy(alpha = 0.22f) else SurfaceCard, RoundedCornerShape(14.dp))
                .padding(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(msg.senderName, color = if (isMe) AccentCyan else Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                RoleBadge(msg.senderRole)
                Spacer(Modifier.weight(1f))
                Text(msg.createdAt, color = TextMuted, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(4.dp))
            Text(msg.text, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
