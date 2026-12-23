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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicepulse.app.data.model.UserProfile
import com.voicepulse.app.ui.components.UserAvatar
import com.voicepulse.app.ui.theme.AccentCyan
import com.voicepulse.app.ui.theme.AccentDanger
import com.voicepulse.app.ui.theme.AccentEmerald
import com.voicepulse.app.ui.theme.AccentGold
import com.voicepulse.app.ui.theme.MidnightBg
import com.voicepulse.app.ui.theme.SurfaceCard
import com.voicepulse.app.ui.theme.TextMuted

@Composable
fun ProfileScreen(
    user: UserProfile,
    directoryUsers: List<UserProfile>,
    onUpdateProfile: (name: String, status: String, bio: String) -> Unit,
    onToggleFriend: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var showEdit by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MidnightBg).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UserAvatar(user.displayName, size = 76.dp, highlightBorder = AccentCyan)
                    Spacer(Modifier.height(10.dp))
                    Text(user.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(user.status, style = MaterialTheme.typography.bodySmall, color = AccentEmerald)
                    if (user.bio.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(user.bio, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("🪙 ${user.coins} عملة", color = AccentGold, fontWeight = FontWeight.Bold)
                        Text("👥 ${user.friendIds.size} صديق", color = AccentCyan, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showEdit = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تعديل الملف")
                        }
                        OutlinedButton(onClick = onSignOut) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = AccentDanger)
                            Spacer(Modifier.width(6.dp))
                            Text("خروج", color = AccentDanger)
                        }
                    }
                }
            }
        }

        item {
            Text("الأعضاء والأصدقاء", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
        }

        items(directoryUsers, key = { it.uid }) { peer ->
            val isFriend = peer.uid in user.friendIds
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(peer.displayName, size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(peer.displayName, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(peer.status, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    IconButton(onClick = { onToggleFriend(peer.uid) }) {
                        Icon(
                            imageVector = if (isFriend) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = if (isFriend) AccentDanger else AccentEmerald
                        )
                    }
                }
            }
        }
    }

    if (showEdit) {
        var name by remember { mutableStateOf(user.displayName) }
        var status by remember { mutableStateOf(user.status) }
        var bio by remember { mutableStateOf(user.bio) }
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("تعديل الملف الشخصي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم") }, singleLine = true)
                    OutlinedTextField(value = status, onValueChange = { status = it }, label = { Text("الحالة") }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("نبذة") })
                }
            },
            confirmButton = {
                Button(onClick = { onUpdateProfile(name, status, bio); showEdit = false }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showEdit = false }) { Text("إلغاء") }
            }
        )
    }
}
