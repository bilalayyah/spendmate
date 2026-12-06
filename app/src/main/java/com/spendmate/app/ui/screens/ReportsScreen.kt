package com.spendmate.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendmate.app.data.TransactionEntity
import com.spendmate.app.data.TransactionType
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.Insights
import com.spendmate.app.domain.TimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportRange { TODAY, LAST_7, LAST_30, THIS_MONTH }

@Composable
fun ReportsScreen(
    transactions: List<TransactionEntity>,
    categoryNames: Map<Long, String>,
    currency: String,
    dailyLimitMinor: Long,
    modifier: Modifier = Modifier
) {
    var range by remember { mutableStateOf(ReportRange.LAST_30) }
    val now = System.currentTimeMillis()
    val (from, to) = when (range) {
        ReportRange.TODAY -> TimeUtils.dayStart(now) to TimeUtils.dayEnd(now)
        ReportRange.LAST_7 -> now - 7 * 86_400_000L to now
        ReportRange.LAST_30 -> now - 30 * 86_400_000L to now
        ReportRange.THIS_MONTH -> TimeUtils.monthStart(now) to TimeUtils.monthEnd(now)
    }
    val inRange = remember(transactions, from, to) {
        transactions.filter { it.timestampMillis in from..to }
    }
    val expenses = inRange.filter { it.type == TransactionType.EXPENSE }
    val income = inRange.filter { it.type == TransactionType.INCOME }
    val spent = expenses.sumOf { it.amountMinor }
    val earned = income.sumOf { it.amountMinor }

    val byCategory = remember(expenses) {
        expenses.groupBy { it.categoryId }
            .map { (id, list) -> (categoryNames[id] ?: "Uncategorized") to list.sumOf { it.amountMinor } }
            .sortedByDescending { it.second }
    }
    val byDay = remember(expenses, range) {
        val days = if (range == ReportRange.LAST_7) 7 else 30
        (0 until days).map { back ->
            val dayStart = TimeUtils.dayStart(now - back * 86_400_000L)
            expenses.filter { it.timestampMillis in dayStart..(dayStart + 86_400_000L - 1) }
                .sumOf { it.amountMinor }
        }.reversed()
    }
    val lastMonth = remember(transactions) {
        val (f, t) = TimeUtils.lastMonthRange(now)
        transactions.filter { it.timestampMillis in f..t }
    }
    val insights = remember(expenses, byCategory) {
        Insights.build(
            thisMonth = transactions.filter { it.timestampMillis in TimeUtils.monthStart(now)..TimeUtils.monthEnd(now) },
            lastMonth = lastMonth,
            categoryTotals = byCategory,
            dailyLimitMinor = dailyLimitMinor,
            currency = currency,
            daysInMonthSoFar = TimeUtils.todayDayOfMonth(),
            daysInMonth = TimeUtils.daysInMonth()
        )
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Reports", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { range = ReportRange.TODAY }) { Text("Today") }
            OutlinedButton(onClick = { range = ReportRange.LAST_7 }) { Text("7 days") }
            OutlinedButton(onClick = { range = ReportRange.LAST_30 }) { Text("30 days") }
            OutlinedButton(onClick = { range = ReportRange.THIS_MONTH }) { Text("This month") }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Income vs expenses", fontWeight = FontWeight.Bold)
                Text("Spent: ${Finance.formatMinor(spent, currency)}")
                Text("Income: ${Finance.formatMinor(earned, currency)}")
                Text("Balance: ${Finance.formatMinor(earned - spent, currency)}", fontWeight = FontWeight.Bold)
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Daily spending", fontWeight = FontWeight.Bold)
                val max = (byDay.maxOrNull() ?: 0L).coerceAtLeast(1L)
                Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                    val barWidth = size.width / byDay.size
                    byDay.forEachIndexed { i, v ->
                        val h = (v.toFloat() / max.toFloat()) * (size.height - 8f)
                        drawRect(
                            color = Color(0xFF2E7D32),
                            topLeft = Offset(i * barWidth + 2f, size.height - h),
                            size = androidx.compose.ui.geometry.Size(barWidth - 4f, h)
                        )
                    }
                }
                Text("All figures come from your real records — no sample data.", fontSize = 12.sp)
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Category breakdown", fontWeight = FontWeight.Bold)
                if (byCategory.isEmpty()) Text("No expenses in this period.")
                byCategory.forEach { (name, total) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name)
                        Text(Finance.formatMinor(total, currency), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Smart insights", fontWeight = FontWeight.Bold)
                if (insights.isEmpty()) Text("Add some expenses and insights will appear here.")
                insights.forEach { Text("• ${it.text}", fontSize = 14.sp) }
            }
        }
        Text("Generated ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}", fontSize = 12.sp)
    }
}
