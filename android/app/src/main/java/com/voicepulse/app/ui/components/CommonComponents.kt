package com.voicepulse.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepulse.app.data.model.MemberRole
import com.voicepulse.app.data.model.VoiceSeat
import com.voicepulse.app.ui.theme.AccentCyan
import com.voicepulse.app.ui.theme.AccentDanger
import com.voicepulse.app.ui.theme.AccentEmerald
import com.voicepulse.app.ui.theme.AccentGold
import com.voicepulse.app.ui.theme.AccentPurple
import com.voicepulse.app.ui.theme.SurfaceElevated
import com.voicepulse.app.ui.theme.TextMuted

@Composable
fun UserAvatar(
    name: String,
    size: Dp = 44.dp,
    highlightBorder: Color? = null
) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "؟"
    val borderMod = if (highlightBorder != null) {
        Modifier.border(2.dp, highlightBorder, CircleShape)
    } else Modifier

    Box(
        modifier = Modifier
            .size(size)
            .then(borderMod)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(AccentPurple, AccentCyan.copy(alpha = 0.8f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp
        )
    }
}

@Composable
fun RoleBadge(role: MemberRole) {
    if (role == MemberRole.MEMBER) return
    val bg = if (role == MemberRole.OWNER) AccentGold.copy(alpha = 0.2f) else AccentCyan.copy(alpha = 0.2f)
    val fg = if (role == MemberRole.OWNER) AccentGold else AccentCyan
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = role.labelAr,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun VoiceSeatCard(
    seat: VoiceSeat,
    isMe: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        seat.userId != null && seat.isSpeaking -> AccentEmerald
        isMe -> AccentCyan
        seat.isLocked -> AccentDanger.copy(alpha = 0.5f)
        else -> Color.White.copy(alpha = 0.08f)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            when {
                seat.userId != null -> UserAvatar(
                    name = seat.displayName ?: "؟",
                    size = 42.dp,
                    highlightBorder = if (seat.isSpeaking) AccentEmerald else null
                )
                seat.isLocked -> Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AccentDanger.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "مقفل", tint = AccentDanger, modifier = Modifier.size(20.dp))
                }
                else -> Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "مايك متاح", tint = TextMuted, modifier = Modifier.size(20.dp))
                }
            }

            if (seat.userId != null) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (seat.isMuted) AccentDanger else AccentEmerald),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (seat.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                seat.userId != null -> seat.displayName ?: "متحدث"
                seat.isLocked -> "مقفل"
                else -> "مايك ${seat.index + 1}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (seat.userId != null) Color.White else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
