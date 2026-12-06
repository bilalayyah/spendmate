package com.spendmate.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendmate.app.data.Settings
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils

/**
 * First-run setup. Every field except currency is optional — the user can skip
 * and change everything later in Settings. Salary is never forced.
 */
@Composable
fun OnboardingScreen(
    onFinish: (Settings) -> Unit,
    modifier: Modifier = Modifier
) {
    var income by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("AED") }
    var rent by remember { mutableStateOf("") }
    var bills by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf("") }
    var food by remember { mutableStateOf("") }
    var savings by remember { mutableStateOf("") }
    var dailyLimit by remember { mutableStateOf("") }

    fun minor(text: String): Long = Finance.parseAmountToMinor(text.ifBlank { "0" }) ?: 0L
    val suggested = Finance.suggestedDailyBudget(
        minor(income),
        minor(rent) + minor(bills) + minor(transport) + minor(food),
        minor(savings),
        Finance.remainingBudgetDays(TimeUtils.todayDayOfMonth(), TimeUtils.daysInMonth())
    )

    fun buildSettings(): Settings = Settings(
        onboardingDone = true,
        currency = currency.ifBlank { "AED" },
        monthlyIncomeMinor = minor(income),
        rentMinor = minor(rent),
        billsMinor = minor(bills),
        transportBudgetMinor = minor(transport),
        foodBudgetMinor = minor(food),
        savingsTargetMinor = minor(savings),
        dailyLimitMinor = if (dailyLimit.isBlank()) -1 else (Finance.parseAmountToMinor(dailyLimit) ?: -1)
    )

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Welcome to SpendMate", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Track Every Expense. Control Every Day. Save More.", fontSize = 14.sp)
        Text("A few optional details help us suggest a daily budget. You can skip any of them.", fontSize = 13.sp)

        @Composable
        fun MoneyField(value: String, onChange: (String) -> Unit, label: String) {
            OutlinedTextField(
                value = value, onValueChange = onChange, label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        MoneyField(income, { income = it }, "Monthly income (optional)")
        OutlinedTextField(
            value = currency, onValueChange = { currency = it }, label = { Text("Currency") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        MoneyField(rent, { rent = it }, "Monthly rent (optional)")
        MoneyField(bills, { bills = it }, "Monthly fixed bills (optional)")
        MoneyField(transport, { transport = it }, "Transport budget (optional)")
        MoneyField(food, { food = it }, "Food budget (optional)")
        MoneyField(savings, { savings = it }, "Monthly savings target (optional)")
        MoneyField(dailyLimit, { dailyLimit = it }, "Daily spending limit (optional — auto if blank)")

        if (suggested > 0) {
            Text(
                "Suggested daily budget: ${Finance.formatMinor(suggested, currency.ifBlank { "AED" })}",
                fontWeight = FontWeight.Bold
            )
        }
        Button(onClick = { onFinish(buildSettings()) }, modifier = Modifier.fillMaxWidth()) {
            Text("Start tracking")
        }
        TextButton(onClick = { onFinish(Settings(onboardingDone = true)) }, modifier = Modifier.fillMaxWidth()) {
            Text("Skip for now")
        }
    }
}
