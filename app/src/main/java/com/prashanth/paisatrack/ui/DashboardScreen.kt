package com.prashanth.paisatrack.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prashanth.paisatrack.data.TxnEntity
import com.prashanth.paisatrack.ui.theme.*
import com.prashanth.paisatrack.vm.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.max

@Composable
fun DashboardScreen(
    state: DashboardState,
    recent: List<TxnEntity>,
    importing: Boolean,
    status: String?,
    onImport: () -> Unit,
    onClear: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(8.dp)) }
        item { HeaderRow(importing, onImport, onClear) }
        if (importing || status != null) item { StatusLine(importing, status) }
        item { SummaryCards(state) }
        if (state.trend.isNotEmpty()) item { TrendCard(state.trend) }
        if (state.accounts.isNotEmpty()) item { AccountsCard(state.accounts) }
        if (state.categories.isNotEmpty()) item { CategoriesCard(state.categories) }
        item {
            Text("Recent transactions", fontWeight = FontWeight.Bold, fontSize = 16.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (recent.isEmpty()) {
            item { EmptyHint(importing) }
        } else {
            items(recent.take(60)) { txn -> TxnRow(txn, txn.id in state.transferIds) }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StatusLine(importing: Boolean, status: String?) {
    val text = if (importing) "Reading your messages…" else (status ?: "")
    Text(text, fontSize = 12.sp, color = Color.Gray)
}

@Composable
private fun HeaderRow(importing: Boolean, onImport: () -> Unit, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("PaisaTrack", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Teal)
            Text("every paisa, tracked automatically", fontSize = 12.sp, color = Color.Gray)
        }
        if (importing) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onImport) { Text("Re-scan") }
        }
    }
}

@Composable
private fun SummaryCards(s: DashboardState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Teal)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Net flow (money in − out)", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                Text(inr(s.netFlow), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("${s.txnCount} transactions tracked", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStat("Money in", inr(s.totalInflow), Green, Modifier.weight(1f))
            MiniStat("Money out", inr(s.totalOutflow), Red, Modifier.weight(1f))
        }
        if (s.transferTotal > 0) {
            MiniStat("Self-transfers (not counted as spend)", inr(s.transferTotal), Amber, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(label, fontSize = 12.sp, color = Color.Gray)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun TrendCard(trend: List<DayPoint>) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Last 14 days", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row {
                LegendDot(Green); Text(" In  ", fontSize = 12.sp, color = Color.Gray)
                LegendDot(Red); Text(" Out", fontSize = 12.sp, color = Color.Gray)
            }
            Spacer(Modifier.height(12.dp))
            val maxV = max(1.0, trend.maxOf { max(it.inflow, it.outflow) })
            Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                val n = trend.size
                val slot = size.width / n
                val barW = slot * 0.28f
                trend.forEachIndexed { i, p ->
                    val cx = i * slot + slot / 2
                    val inH = (p.inflow / maxV * size.height).toFloat()
                    val outH = (p.outflow / maxV * size.height).toFloat()
                    drawRect(Green, topLeft = Offset(cx - barW - 2, size.height - inH),
                        size = androidx.compose.ui.geometry.Size(barW, inH))
                    drawRect(Red, topLeft = Offset(cx + 2, size.height - outH),
                        size = androidx.compose.ui.geometry.Size(barW, outH))
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color) {
    Canvas(Modifier.size(10.dp).padding(top = 4.dp)) { drawCircle(color) }
}

@Composable
private fun AccountsCard(accounts: List<AccountSummary>) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Accounts", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            accounts.forEach { a ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("A/c ${a.account}", fontWeight = FontWeight.SemiBold)
                        Text("${a.txnCount} txns · in ${inr(a.inflow)} · out ${inr(a.outflow)}",
                            fontSize = 11.sp, color = Color.Gray)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (a.latestBalance != null)
                            Text(inr(a.latestBalance), fontWeight = FontWeight.Bold, color = Teal)
                        Text(inr(a.net), fontSize = 12.sp,
                            color = if (a.net >= 0) Green else Red)
                    }
                }
                Divider()
            }
        }
    }
}

@Composable
private fun CategoriesCard(categories: List<CategorySummary>) {
    val total = max(1.0, categories.sumOf { it.total })
    val palette = listOf(Teal, Amber, GreenLight, RedLight, Color(0xFF7E57C2),
        Color(0xFF26A69A), Color(0xFFFF7043), Color(0xFF42A5F5))
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Spending by category", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            categories.take(8).forEachIndexed { i, c ->
                val frac = (c.total / total).toFloat()
                Column(Modifier.padding(vertical = 5.dp)) {
                    Row {
                        Text(c.category, Modifier.weight(1f), fontSize = 13.sp)
                        Text(inr(c.total), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.fillMaxWidth().height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.LightGray.copy(alpha = 0.3f))
                    ) {
                        Box(
                            Modifier.fillMaxWidth(frac).height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette[i % palette.size])
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TxnRow(txn: TxnEntity, isTransfer: Boolean) {
    val credit = txn.type == "CREDIT"
    Card {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (isTransfer) "Self-transfer" else txn.counterparty.ifBlank { "—" },
                    fontWeight = FontWeight.SemiBold, maxLines = 1
                )
                Text(
                    "${txn.category} · A/c ${txn.account}" + if (txn.isCard) " · Card" else "",
                    fontSize = 11.sp, color = Color.Gray, maxLines = 1
                )
                Text(formatTime(txn.timestamp), fontSize = 10.sp, color = Color.Gray)
            }
            Text(
                (if (credit) "+" else "−") + inr(txn.amount),
                color = when { isTransfer -> Amber; credit -> Green; else -> Red },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyHint(importing: Boolean) {
    Card {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (importing) {
                Text("Reading your messages…", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Scanning your inbox for bank and UPI transactions.",
                    fontSize = 13.sp, color = Color.Gray)
            } else {
                Text("No transactions found yet", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "No bank/UPI transaction messages were recognised in your inbox. New " +
                        "transaction SMS will appear here the moment they arrive. If you do have " +
                        "bank messages, tap Re-scan — and if one still isn't picked up, share the " +
                        "format so it can be added.",
                    fontSize = 13.sp, color = Color.Gray
                )
            }
        }
    }
}
