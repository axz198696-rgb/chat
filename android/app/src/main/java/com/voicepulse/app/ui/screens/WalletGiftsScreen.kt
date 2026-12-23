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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepulse.app.data.model.GiftItem
import com.voicepulse.app.data.model.WalletTransaction
import com.voicepulse.app.ui.theme.AccentDanger
import com.voicepulse.app.ui.theme.AccentEmerald
import com.voicepulse.app.ui.theme.AccentGold
import com.voicepulse.app.ui.theme.AccentPurple
import com.voicepulse.app.ui.theme.MidnightBg
import com.voicepulse.app.ui.theme.SurfaceCard
import com.voicepulse.app.ui.theme.SurfaceElevated
import com.voicepulse.app.ui.theme.TextMuted

@Composable
fun WalletGiftsScreen(
    coins: Int,
    gifts: List<GiftItem>,
    transactions: List<WalletTransaction>,
    isFirebaseBacked: Boolean,
    onClaimDailyBonus: () -> Unit,
    onAddDemoCoins: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MidnightBg).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("محفظة العملات", style = MaterialTheme.typography.titleMedium, color = TextMuted)
                    Spacer(Modifier.height(6.dp))
                    Text("🪙 $coins", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = AccentGold)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onClaimDailyBonus,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                        ) {
                            Text("المكافأة اليومية +100")
                        }
                        if (!isFirebaseBacked) {
                            OutlinedButton(onClick = { onAddDemoCoins(250) }) {
                                Text("شحن تجريبي +250")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("متجر الهدايا الافتراضية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(gifts, key = { it.id }) { gift ->
                    Column(
                        modifier = Modifier
                            .width(106.dp)
                            .background(SurfaceElevated, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(gift.icon, fontSize = 32.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(gift.nameAr, style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Text("🪙 ${gift.cost}", style = MaterialTheme.typography.labelSmall, color = AccentGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text("سجل العمليات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
        }

        items(transactions, key = { it.id }) { tx ->
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.note, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        Text(tx.createdAt, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = if (tx.amount >= 0) "+${tx.amount}" else "${tx.amount}",
                        color = if (tx.amount >= 0) AccentEmerald else AccentDanger,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
