package com.spendmate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendmate.app.data.Settings
import com.spendmate.app.domain.Finance

@Composable
fun SettingsScreen(
    settings: Settings,
    onUpdate: (Settings) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onDeleteAll: () -> Unit,
    onShowPrivacyOptions: () -> Unit,
    onToggleBubble: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPin by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    fun moneyField(value: Long, label: String, apply: (Settings, Long) -> Settings): @Composable () -> Unit = {
        var text by remember(settings) { mutableStateOf(if (value > 0) (value / 100.0).toString() else "") }
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                val minor = Finance.parseAmountToMinor(it.ifBlank { "0" }, settings.currency)
                if (minor != null) onUpdate(apply(settings, minor))
            },
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)

        Text("Budget", fontWeight = FontWeight.Bold)
        moneyField(settings.monthlyIncomeMinor, "Monthly income") { s, v -> s.copy(monthlyIncomeMinor = v) }()
        moneyField(settings.rentMinor, "Monthly rent") { s, v -> s.copy(rentMinor = v) }()
        moneyField(settings.billsMinor, "Monthly fixed bills") { s, v -> s.copy(billsMinor = v) }()
        moneyField(settings.transportBudgetMinor, "Transport budget") { s, v -> s.copy(transportBudgetMinor = v) }()
        moneyField(settings.foodBudgetMinor, "Food budget") { s, v -> s.copy(foodBudgetMinor = v) }()
        moneyField(settings.savingsTargetMinor, "Monthly savings target") { s, v -> s.copy(savingsTargetMinor = v) }()
        var dailyText by remember(settings) {
            mutableStateOf(if (settings.dailyLimitMinor > 0) (settings.dailyLimitMinor / 100.0).toString() else "")
        }
        OutlinedTextField(
            value = dailyText,
            onValueChange = {
                dailyText = it
                val minor = if (it.isBlank()) -1 else (Finance.parseAmountToMinor(it, settings.currency) ?: -1)
                onUpdate(settings.copy(dailyLimitMinor = minor))
            },
            label = { Text("Daily spending limit (blank = auto)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Carry forward unused budget")
            Switch(checked = settings.carryForwardUnused, onCheckedChange = { onUpdate(settings.copy(carryForwardUnused = it)) })
        }
        OutlinedTextField(
            value = settings.currency,
            onValueChange = { onUpdate(settings.copy(currency = it.uppercase())) },
            label = { Text("Currency") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )

        Text("Notifications", fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Budget reminders")
            Switch(checked = settings.notificationsEnabled, onCheckedChange = { onUpdate(settings.copy(notificationsEnabled = it)) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Morning reminder")
            Switch(checked = settings.morningReminderEnabled, onCheckedChange = { onUpdate(settings.copy(morningReminderEnabled = it)) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Evening summary")
            Switch(checked = settings.eveningSummaryEnabled, onCheckedChange = { onUpdate(settings.copy(eveningSummaryEnabled = it)) })
        }

        Text("Home screen & bubble", fontWeight = FontWeight.Bold)
        Text("Add the SpendMate widget from your launcher — small, medium and large sizes show your remaining budget.", fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Floating budget bubble")
            Switch(checked = settings.bubbleEnabled, onCheckedChange = { onToggleBubble(it) })
        }
        Text("The bubble is off by default and asks for overlay permission only when you enable it.", fontSize = 12.sp)

        Text("Appearance", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onUpdate(settings.copy(themeMode = "SYSTEM")) }) { Text("System") }
            OutlinedButton(onClick = { onUpdate(settings.copy(themeMode = "LIGHT")) }) { Text("Light") }
            OutlinedButton(onClick = { onUpdate(settings.copy(themeMode = "DARK")) }) { Text("Dark") }
        }

        Text("Security", fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = { showPin = true }) {
            Text(if (settings.pinHash.isEmpty()) "Set PIN lock" else "Change PIN lock")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Biometric unlock")
            Switch(
                checked = settings.biometricEnabled,
                onCheckedChange = { onUpdate(settings.copy(biometricEnabled = it)) }
            )
        }

        Text("Data & privacy", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExportBackup) { Text("Backup") }
            OutlinedButton(onClick = onImportBackup) { Text("Restore") }
        }
        OutlinedButton(onClick = onShowPrivacyOptions) { Text("Privacy options (ads consent)") }
        OutlinedButton(onClick = { showDelete = true }) { Text("Delete all my data") }
        Text("SpendMate — Daily Expense Tracker. Version 1.0.0. Your financial data stays on your device.", fontSize = 12.sp)
    }

    if (showPin) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPin = false },
            title = { Text("Set PIN lock") },
            text = {
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("4–6 digit PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { if (pin.length >= 4) { onSetPin(pin); showPin = false } }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPin = false }) { Text("Cancel") } }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete all my data?") },
            text = { Text("This permanently deletes every transaction, goal and setting on this device. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { onDeleteAll(); showDelete = false }) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } }
        )
    }
}
