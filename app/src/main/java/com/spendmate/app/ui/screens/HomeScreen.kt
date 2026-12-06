package com.spendmate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendmate.app.data.TransactionEntity
import com.spendmate.app.domain.Finance
import com.spendmate.app.ui.DashboardState
import com.spendmate.app.ui.components.BudgetRing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    dashboard: DashboardState,
    currency: String,
    recent: List<TransactionEntity>,
    categoryNames: Map<Long, String>,
    onQuickAdd: (String) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var input by remember { mutableStateOf("") }
    val status = Finance.status(dashboard.dailyLimitMinor, dashboard.spentTodayMinor)
    val remainingText = if (dashboard.remainingMinor >= 0) {
        Finance.formatMinor(dashboard.remainingMinor, currency)
    } else {
        "-${Finance.formatMinor(-dashboard.remainingMinor, currency)}"
    }
    val scroll = rememberScrollState()

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick expense input — the highest-priority feature. One field, one tap.
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Add an expense", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Type an amount, optionally with a note — e.g. 2, 2 tea, 15 taxi.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Amount") },
                        placeholder = { Text("2 tea") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { if (input.isNotBlank()) { onQuickAdd(input); input = "" } },
                        modifier = Modifier.padding(start = 8.dp)
                    ) { Text("Add") }
                }
            }
        }

        // Daily budget ring.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Today's Budget", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                BudgetRing(
                    usedPercent = dashboard.usedPercent,
                    status = status,
                    centerText = "${dashboard.usedPercent}%"
                )
                Spacer(Modifier.height(8.dp))
                Text("Daily Budget: ${Finance.formatMinor(dashboard.dailyLimitMinor, currency)}", fontSize = 15.sp)
                Text("Spent Today: ${Finance.formatMinor(dashboard.spentTodayMinor, currency)}", fontSize = 15.sp)
                Text(
                    "Remaining: $remainingText",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    color = com.spendmate.app.ui.theme.statusColor(status)
                )
                if (dashboard.remainingMinor in 0..500 && dashboard.dailyLimitMinor > 0) {
                    Text("You have only $remainingText remaining for today.", fontSize = 13.sp)
                }
                if (dashboard.remainingMinor < 0) {
                    Text(
                        "You exceeded today's budget by ${Finance.formatMinor(-dashboard.remainingMinor, currency)}.",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Summary cards.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("This week", Finance.formatMinor(dashboard.spentWeekMinor, currency), Modifier.weight(1f))
            StatCard("This month", Finance.formatMinor(dashboard.spentMonthMinor, currency), Modifier.weight(1f))
            StatCard("Income", Finance.formatMinor(dashboard.incomeMonthMinor, currency), Modifier.weight(1f))
        }

        // Recent transactions.
        Text("Recent transactions", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (recent.isEmpty()) {
            Text("No expenses yet. Add your first one above — try \"2 tea\".", fontSize = 14.sp)
        }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        recent.take(10).forEach { tx ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tx.description.ifBlank { categoryNames[tx.categoryId] ?: "Expense" },
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${categoryNames[tx.categoryId] ?: "Uncategorized"} • ${timeFmt.format(Date(tx.timestampMillis))}",
                            fontSize = 12.sp
                        )
                    }
                    Text(Finance.formatMinor(tx.amountMinor, currency), fontWeight = FontWeight.Bold)
                    Button(onClick = { onDelete(tx) }, modifier = Modifier.padding(start = 8.dp)) {
                        Text("Delete")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, fontSize = 12.sp)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}
