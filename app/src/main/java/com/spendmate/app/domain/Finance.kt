package com.spendmate.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToInt

/** Budget status colour thresholds from the product spec. */
enum class BudgetStatus { GREEN, ORANGE, RED, DARK_RED }

object Finance {
    /** Minor units per major unit for the currencies we support (AED = 100 fils). */
    fun minorPerMajor(currency: String): Long = when (currency.uppercase()) {
        "JPY", "KRW" -> 1L
        else -> 100L
    }

    /** Parse a user-typed decimal amount ("15.50") into minor units, or null if invalid. */
    fun parseAmountToMinor(text: String, currency: String = "AED"): Long? {
        val clean = text.trim().replace(",", "")
        if (clean.isEmpty()) return null
        val bd = runCatching { BigDecimal(clean) }.getOrNull() ?: return null
        if (bd <= BigDecimal.ZERO) return null
        if (bd.scale() > 2) return null
        return bd.multiply(BigDecimal(minorPerMajor(currency)))
            .setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun formatMinor(amountMinor: Long, currency: String = "AED"): String {
        val fmt = NumberFormat.getCurrencyInstance(Locale.US)
        runCatching { fmt.currency = Currency.getInstance(currency) }
        fmt.maximumFractionDigits = if (minorPerMajor(currency) == 1L) 0 else 2
        fmt.minimumFractionDigits = fmt.maximumFractionDigits
        return fmt.format(amountMinor.toDouble() / minorPerMajor(currency))
    }

    /** Remaining allowance for today. Negative means over budget. */
    fun remaining(dailyLimitMinor: Long, spentMinor: Long): Long = dailyLimitMinor - spentMinor

    /** Whole percent of the daily budget used (0 when no limit is set). */
    fun usedPercent(dailyLimitMinor: Long, spentMinor: Long): Int {
        if (dailyLimitMinor <= 0) return 0
        return ((spentMinor.toDouble() / dailyLimitMinor.toDouble()) * 100).roundToInt()
    }

    fun status(dailyLimitMinor: Long, spentMinor: Long): BudgetStatus {
        if (dailyLimitMinor <= 0) return BudgetStatus.GREEN
        val pct = spentMinor.toDouble() / dailyLimitMinor.toDouble()
        return when {
            pct < 0.70 -> BudgetStatus.GREEN
            pct < 0.90 -> BudgetStatus.ORANGE
            pct <= 1.0 -> BudgetStatus.RED
            else -> BudgetStatus.DARK_RED
        }
    }

    /**
     * Suggested daily budget = (income - fixed expenses - savings) / remaining budget days.
     * Returns 0 when there is no money left to allocate.
     */
    fun suggestedDailyBudget(
        monthlyIncomeMinor: Long,
        fixedExpensesMinor: Long,
        savingsMinor: Long,
        remainingDays: Int
    ): Long {
        if (remainingDays <= 0) return 0
        val available = monthlyIncomeMinor - fixedExpensesMinor - savingsMinor
        if (available <= 0) return 0
        return available / remainingDays
    }

    fun savingsProgress(savedMinor: Long, targetMinor: Long): Int {
        if (targetMinor <= 0) return 0
        return ((savedMinor.toDouble() / targetMinor.toDouble()) * 100).roundToInt()
            .coerceIn(0, 100)
    }

    /** Days in the current budget month that are still ahead, including today. */
    fun remainingBudgetDays(todayDay: Int, daysInMonth: Int): Int =
        (daysInMonth - todayDay + 1).coerceAtLeast(1)
}
