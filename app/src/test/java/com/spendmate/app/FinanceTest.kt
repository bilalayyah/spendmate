package com.spendmate.app

import com.spendmate.app.domain.BudgetStatus
import com.spendmate.app.domain.ExpenseParser
import com.spendmate.app.domain.Finance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 10 master-prompt scenarios, tested at the pure-logic level (tests 1–4, 7),
 * plus parser behaviour. Database scenarios (5, 6, 9) live in RepositoryTest.
 */
class FinanceTest {

    // TEST 1: Daily budget AED 50, add AED 2 -> spent 2, remaining 48, used 4%.
    @Test
    fun test1_addTwo() {
        assertEquals(200L, Finance.parseAmountToMinor("2"))
        assertEquals(4800L, Finance.remaining(5000, 200))
        assertEquals(4, Finance.usedPercent(5000, 200))
        assertEquals(BudgetStatus.GREEN, Finance.status(5000, 200))
    }

    // TEST 2: Add AED 10 more -> spent 12, remaining 38, used 24%.
    @Test
    fun test2_addTenMore() {
        assertEquals(3800L, Finance.remaining(5000, 1200))
        assertEquals(24, Finance.usedPercent(5000, 1200))
        assertEquals(BudgetStatus.GREEN, Finance.status(5000, 1200))
    }

    // TEST 3: Add AED 40 more -> spent 52, remaining -2, budget exceeded.
    @Test
    fun test3_exceeded() {
        assertEquals(-200L, Finance.remaining(5000, 5200))
        assertEquals(104, Finance.usedPercent(5000, 5200))
        assertEquals(BudgetStatus.DARK_RED, Finance.status(5000, 5200))
    }

    // TEST 4: Delete AED 40 -> back to spent 12, remaining 38.
    @Test
    fun test4_afterDelete() {
        assertEquals(3800L, Finance.remaining(5000, 1200))
        assertEquals(24, Finance.usedPercent(5000, 1200))
    }

    // TEST 7: Budget 50 -> 60 recalculates correctly.
    @Test
    fun test7_budgetChange() {
        assertEquals(4800L, Finance.remaining(6000, 1200))
        assertEquals(20, Finance.usedPercent(6000, 1200))
    }

    // Threshold boundaries.
    @Test
    fun statusThresholds() {
        assertEquals(BudgetStatus.GREEN, Finance.status(5000, 3499))
        assertEquals(BudgetStatus.ORANGE, Finance.status(5000, 3500))
        assertEquals(BudgetStatus.ORANGE, Finance.status(5000, 4499))
        assertEquals(BudgetStatus.RED, Finance.status(5000, 4500))
        assertEquals(BudgetStatus.RED, Finance.status(5000, 5000))
        assertEquals(BudgetStatus.DARK_RED, Finance.status(5000, 5001))
    }

    // Suggested daily budget = (income - fixed - savings) / remaining days.
    @Test
    fun suggestedDailyBudget() {
        // Income 5000, fixed 2000, savings 500, 25 days left -> (5000-2000-500)/25 = 100.
        assertEquals(10000L, Finance.suggestedDailyBudget(500_000, 200_000, 50_000, 25))
        assertEquals(0L, Finance.suggestedDailyBudget(100_000, 200_000, 0, 25))
        assertEquals(0L, Finance.suggestedDailyBudget(500_000, 200_000, 50_000, 0))
    }

    // Savings progress.
    @Test
    fun savingsProgress() {
        assertEquals(33, Finance.savingsProgress(650_00, 2000_00)) // 32.5% rounds to 33
        assertEquals(0, Finance.savingsProgress(0, 2000_00))
        assertEquals(100, Finance.savingsProgress(3000_00, 2000_00))
    }

    // Quick-add parsing: "2", "2 tea", "15 taxi".
    @Test
    fun parserPlainNumber() {
        val p = ExpenseParser.parse("2")!!
        assertEquals(200L, p.amountMinor)
        assertEquals("", p.description)
        assertEquals("Uncategorized", p.detectedCategory)
    }

    @Test
    fun parserTea() {
        val p = ExpenseParser.parse("2 tea")!!
        assertEquals(200L, p.amountMinor)
        assertEquals("tea", p.description)
        assertEquals("Food & Drinks", p.detectedCategory)
    }

    @Test
    fun parserTaxi() {
        val p = ExpenseParser.parse("15 taxi")!!
        assertEquals(1500L, p.amountMinor)
        assertEquals("Transport", p.detectedCategory)
    }

    @Test
    fun parserGroceriesAndBills() {
        assertEquals("Groceries", ExpenseParser.parse("25 groceries")!!.detectedCategory)
        assertEquals("Bills", ExpenseParser.parse("120 electricity")!!.detectedCategory)
        assertEquals("Petrol", ExpenseParser.parse("50 petrol")!!.detectedCategory)
        assertEquals("Shopping", ExpenseParser.parse("80 shopping")!!.detectedCategory)
        assertEquals("Food & Drinks", ExpenseParser.parse("40 restaurant")!!.detectedCategory)
        assertEquals("Uncategorized", ExpenseParser.parse("10 zzzqqq")!!.detectedCategory)
    }

    @Test
    fun parserInvalid() {
        assertNull(ExpenseParser.parse("tea"))
        assertNull(ExpenseParser.parse(""))
        assertNull(ExpenseParser.parse("-5"))
        assertNull(ExpenseParser.parse("0"))
    }

    @Test
    fun parserDecimal() {
        assertEquals(1550L, ExpenseParser.parse("15.50")!!.amountMinor)
        assertTrue(Finance.parseAmountToMinor("15.555") == null)
    }
}
