package com.spendmate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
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
import com.spendmate.app.data.SavingsGoalEntity
import com.spendmate.app.domain.Finance

@Composable
fun SavingsScreen(
    goals: List<SavingsGoalEntity>,
    balances: Map<Long, Long>,
    currency: String,
    onAddGoal: (String, Long) -> Unit,
    onTransfer: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAdd by remember { mutableStateOf(false) }
    var activeGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var transferIsWithdrawal by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Savings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Savings are transfers, not expenses — moving money here never inflates your spending totals.",
            fontSize = 13.sp
        )
        Button(onClick = { showAdd = true }) { Text("New savings goal") }
        if (goals.isEmpty()) {
            Text("No goals yet. Try one: Emergency Fund, New Phone, Travel, Car, Family Savings.")
        }
        goals.forEach { goal ->
            val saved = balances[goal.id] ?: 0L
            val pct = Finance.savingsProgress(saved, goal.targetMinor)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(goal.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Target: ${Finance.formatMinor(goal.targetMinor, currency)}")
                    Text("Saved: ${Finance.formatMinor(saved, currency)}")
                    Text("Remaining: ${Finance.formatMinor((goal.targetMinor - saved).coerceAtLeast(0), currency)}")
                    LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("Progress: $pct%")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { activeGoal = goal; transferIsWithdrawal = false }) {
                            Text("Add money")
                        }
                        OutlinedButton(onClick = { activeGoal = goal; transferIsWithdrawal = true }) {
                            Text("Withdraw")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New savings goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Goal name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target amount") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Finance.parseAmountToMinor(target, currency)
                    if (name.isNotBlank() && minor != null) onAddGoal(name.trim(), minor)
                    showAdd = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }

    activeGoal?.let { goal ->
        var amount by remember(goal) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { activeGoal = null },
            title = { Text(if (transferIsWithdrawal) "Withdraw from ${goal.name}" else "Add to ${goal.name}") },
            text = {
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it },
                    label = { Text("Amount") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Finance.parseAmountToMinor(amount, currency)
                    if (minor != null) onTransfer(goal.id, if (transferIsWithdrawal) -minor else minor)
                    activeGoal = null
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { activeGoal = null }) { Text("Cancel") } }
        )
    }
}
