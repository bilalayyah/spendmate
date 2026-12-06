package com.spendmate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendmate.app.data.TransactionEntity
import com.spendmate.app.domain.Finance
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionsScreen(
    transactions: List<TransactionEntity>,
    categoryNames: Map<Long, String>,
    currency: String,
    onDelete: (TransactionEntity) -> Unit,
    onUpdate: (TransactionEntity) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    val filtered = remember(transactions, query) {
        if (query.isBlank()) transactions
        else transactions.filter {
            it.description.contains(query, ignoreCase = true) ||
                (categoryNames[it.categoryId] ?: "").contains(query, ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text("Transactions", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExportCsv) { Text("Export CSV") }
            OutlinedButton(onClick = onExportPdf) { Text("Export PDF") }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.id }) { tx ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                tx.description.ifBlank { categoryNames[tx.categoryId] ?: "Expense" },
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${categoryNames[tx.categoryId] ?: "Uncategorized"} • ${tx.type} • ${dateFmt.format(Date(tx.timestampMillis))}",
                                fontSize = 12.sp
                            )
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text(Finance.formatMinor(tx.amountMinor, currency), fontWeight = FontWeight.Bold)
                            Row {
                                TextButton(onClick = { editing = tx }) { Text("Edit") }
                                TextButton(onClick = { onDelete(tx) }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { tx ->
        var amountText by remember(tx) { mutableStateOf((tx.amountMinor / 100.0).toString()) }
        var desc by remember(tx) { mutableStateOf(tx.description) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit transaction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText, onValueChange = { amountText = it },
                        label = { Text("Amount") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc, onValueChange = { desc = it },
                        label = { Text("Description") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Finance.parseAmountToMinor(amountText, currency)
                    if (minor != null) {
                        onUpdate(tx.copy(amountMinor = minor, description = desc))
                    }
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Cancel") }
            }
        )
    }
}
