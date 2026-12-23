package com.voicepulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicepulse.app.data.model.ChatRoom
import com.voicepulse.app.data.model.MemberRole
import com.voicepulse.app.data.model.ModAction
import com.voicepulse.app.ui.components.RoleBadge
import com.voicepulse.app.ui.theme.AccentDanger
import com.voicepulse.app.ui.theme.AccentEmerald
import com.voicepulse.app.ui.theme.AccentGold
import com.voicepulse.app.ui.theme.MidnightBg
import com.voicepulse.app.ui.theme.SurfaceCard
import com.voicepulse.app.ui.theme.TextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationScreen(
    room: ChatRoom,
    currentUserId: String,
    onBack: () -> Unit,
    onAction: (targetUid: String, action: ModAction) -> Unit,
    onToggleSeatLock: (seatIndex: Int, locked: Boolean) -> Unit
) {
    val isOwner = room.roleOf(currentUserId) == MemberRole.OWNER

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceCard),
                title = { Text("لوحة الإشراف • ${room.title}", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("قفل / فتح مقاعد المايك", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(room.seats, key = { it.index }) { seat ->
                        FilterChip(
                            selected = seat.isLocked,
                            onClick = { onToggleSeatLock(seat.index, !seat.isLocked) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (seat.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = null
                                )
                            },
                            label = { Text("مايك ${seat.index + 1}") }
                        )
                    }
                }
            }

            item {
                Text("الأعضاء والصلاحيات (${room.members.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }

            items(room.members, key = { it.uid }) { member ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(member.displayName, fontWeight = FontWeight.Bold, color = Color.White)
                            RoleBadge(member.role)
                            if (member.isMuted) {
                                Text("مكتوم", color = AccentDanger, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (member.uid != currentUserId && member.role != MemberRole.OWNER) {
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (isOwner) {
                                    item {
                                        TextButton(onClick = {
                                            onAction(
                                                member.uid,
                                                if (member.role == MemberRole.MODERATOR) ModAction.DEMOTE_MOD else ModAction.PROMOTE_MOD
                                            )
                                        }) {
                                            Text(
                                                if (member.role == MemberRole.MODERATOR) "إزالة إشراف" else "ترقية لمشرف",
                                                color = AccentGold
                                            )
                                        }
                                    }
                                }
                                item {
                                    TextButton(onClick = {
                                        onAction(member.uid, if (member.isMuted) ModAction.UNMUTE else ModAction.MUTE)
                                    }) {
                                        Text(if (member.isMuted) "فك الكتم" else "كتم", color = AccentEmerald)
                                    }
                                }
                                item {
                                    TextButton(onClick = { onAction(member.uid, ModAction.REMOVE_SEAT) }) {
                                        Text("إنزال من المايك")
                                    }
                                }
                                item {
                                    TextButton(onClick = { onAction(member.uid, ModAction.KICK) }) {
                                        Text("طرد", color = AccentDanger)
                                    }
                                }
                                item {
                                    TextButton(onClick = { onAction(member.uid, ModAction.BAN) }) {
                                        Text("حظر", color = AccentDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (room.bannedIds.isNotEmpty()) {
                item {
                    Text("المحظورون (${room.bannedIds.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AccentDanger)
                }
                items(room.bannedIds, key = { it }) { bannedUid ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(bannedUid, color = Color.White)
                            TextButton(onClick = { onAction(bannedUid, ModAction.UNBAN) }) {
                                Text("فك الحظر", color = AccentEmerald)
                            }
                        }
                    }
                }
            }

            item {
                Text("سجل الإشراف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }
            if (room.moderationLogs.isEmpty()) {
                item { Text("لا توجد إجراءات إشرافية مسجلة بعد.", color = TextMuted) }
            } else {
                items(room.moderationLogs, key = { it.id }) { log ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(SurfaceCard, RoundedCornerShape(10.dp)).padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${log.actorName}: ${log.action} (${log.targetId})", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Text(log.createdAt, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
