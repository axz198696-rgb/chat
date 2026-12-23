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
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.voicepulse.app.ui.components.UserAvatar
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
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendGift: (receiverId: String, giftId: String) -> Unit,
    onOpenModeration: () -> Unit
) {
    var messageInput by remember { mutableStateOf("") }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showMembersSheet by remember { mutableStateOf(false) }

    val myRole = room.roleOf(currentUserId)
    val isMod = myRole != MemberRole.MEMBER
    val capacityProgress = (room.activeCount.toFloat() / room.maxMembers.coerceAtLeast(1)).coerceIn(0f, 1f)
    val capacityColor = if (room.isFull) AccentDanger else AccentEmerald

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceCard),
                title = {
                    Column {
                        Text(room.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (room.isFull) "${room.activeCount}/${room.maxMembers} شخص (ممتلئة)" else "${room.activeCount}/${room.maxMembers} شخص داخل الغرفة",
                            style = MaterialTheme.typography.labelSmall,
                            color = capacityColor
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { showMembersSheet = true }) {
                        Icon(Icons.Rounded.Groups, contentDescription = "الأعضاء", tint = AccentCyan)
                    }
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
            // Compact room capacity bar (X / 25)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp)
                    .background(SurfaceCard, RoundedCornerShape(12.dp))
                    .clickable { showMembersSheet = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = capacityColor, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("غرفة دردشة نصية", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("${room.activeCount} / ${room.maxMembers}", style = MaterialTheme.typography.labelSmall, color = capacityColor, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { capacityProgress },
                        color = capacityColor,
                        trackColor = SurfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(5.dp)
                    )
                }
            }

            // Full-height text chat messages stream
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(room.messages, key = { it.id }) { msg ->
                    RoomMessageRow(msg = msg, isMe = msg.senderId == currentUserId)
                }
            }

            // Bottom composer & gift bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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

    if (showMembersSheet) {
        ModalBottomSheet(onDismissRequest = { showMembersSheet = false }, containerColor = SurfaceCard) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "الأعضاء المتواجدون (${room.activeCount}/${room.maxMembers})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(room.members, key = { it.uid }) { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceElevated, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAvatar(member.displayName, size = 36.dp)
                            Text(member.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (member.isMuted) {
                                Text("مكتوم", color = AccentDanger, style = MaterialTheme.typography.labelSmall)
                            }
                            RoleBadge(member.role)
                        }
                    }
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
