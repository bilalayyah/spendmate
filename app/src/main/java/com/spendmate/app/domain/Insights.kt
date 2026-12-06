package com.spendmate.app.domain

import com.spendmate.app.data.CategorySum
import com.spendmate.app.data.TransactionEntity
import com.spendmate.app.data.TransactionType
import java.util.Calendar
import java.util.TimeZone

/**
 * Local insights engine. Every insight is computed from real records passed in —
 * nothing is invented, and with no data the engine returns an empty list.
 */
object Insights {
    data class Insight(val text: String)

    fun build(
        thisMonth: List<TransactionEntity>,
        lastMonth: List<TransactionEntity>,
        categoryTotals: List<Pair<String, Long>>,
        dailyLimitMinor: Long,
        currency: String,
        daysInMonthSoFar: Int,
        daysInMonth: Int
    ): List<Insight> {
        val out = mutableListOf<Insight>()
        if (thisMonth.isEmpty()) return out

        val expenses = thisMonth.filter { it.type == TransactionType.EXPENSE }
        if (expenses.isEmpty()) return out
        val spent = expenses.sumOf { it.amountMinor }
        val fmt = { v: Long -> Finance.formatMinor(v, currency) }

        // Highest spending category.
        categoryTotals.maxByOrNull { it.second }?.let { (name, total) ->
            if (total > 0) out += Insight("Your highest spending category is $name (${fmt(total)}).")
        }

        // Coffee-style single-category callout.
        val coffee = expenses.filter {
            it.description.lowercase().contains("coffee") || it.description.lowercase().contains("tea")
        }.sumOf { it.amountMinor }
        if (coffee > 0) out += Insight("You spent ${fmt(coffee)} on tea and coffee this month.")

        // Month-over-month change.
        val lastSpent = lastMonth.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        if (lastSpent > 0) {
            val change = ((spent - lastSpent).toDouble() / lastSpent * 100).toInt()
            val dir = if (change >= 0) "increased" else "decreased"
            val top = categoryTotals.maxByOrNull { it.second }?.first ?: "spending"
            out += Insight("Your $top expenses $dir by ${kotlin.math.abs(change)}% compared with last month.")
        }

        // Average daily spending.
        if (daysInMonthSoFar > 0) {
            out += Insight("Your average daily spending is ${fmt(spent / daysInMonthSoFar)}.")
        }

        // Days within budget — computed from per-day totals.
        if (dailyLimitMinor > 0) {
            val byDay = expenses.groupBy { dayKey(it.timestampMillis) }
                .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            val within = (1..daysInMonthSoFar).count { day ->
                val cal = Calendar.getInstance(TimeZone.getDefault())
                val key = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}-$day"
                (byDay[key] ?: 0L) <= dailyLimitMinor
            }
            out += Insight("You stayed within your daily budget on $within days this month.")
            // Runway warning.
            val remainingDays = daysInMonth - daysInMonthSoFar
            if (remainingDays > 0) {
                val monthlyBudget = dailyLimitMinor * daysInMonth
                val projected = spent + (spent / daysInMonthSoFar) * remainingDays
                if (projected > monthlyBudget) {
                    out += Insight("At your current spending rate, you may exceed your monthly budget.")
                }
            }
        }
        return out
    }

    private fun dayKey(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = millis }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}-${cal.get(Calendar.DAY_OF_MONTH)}"
    }
}
