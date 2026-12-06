package com.spendmate.app.data

import com.spendmate.app.domain.ExpenseParser
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Single entry point for all financial operations.
 * Invariants enforced here:
 *  - Savings movements are TRANSFER rows, never EXPENSE rows (no double-counting).
 *  - Overspending never blocks recording an expense.
 *  - Duplicate submissions are rejected (same amount + description within 2 seconds).
 */
class SpendMateRepository(
    private val db: AppDatabase,
    val settings: SettingsRepository,
    private val onDataChanged: () -> Unit = {}
) {
    private val txDao get() = db.transactionDao()
    private val catDao get() = db.categoryDao()
    private val goalDao get() = db.savingsGoalDao()
    private val incomeDao get() = db.recurringIncomeDao()

    val recentTransactions: Flow<List<TransactionEntity>> = txDao.recent(50)
    val allTransactions: Flow<List<TransactionEntity>> = txDao.all()
    val categories: Flow<List<CategoryEntity>> = catDao.all()
    val savingsGoals: Flow<List<SavingsGoalEntity>> = goalDao.active()
    val recurringIncome: Flow<List<RecurringIncomeEntity>> = incomeDao.all()

    /** Effective daily limit: manual value, or the suggested budget when set to auto (-1). */
    suspend fun effectiveDailyLimit(s: Settings): Long {
        if (s.dailyLimitMinor > 0) return s.dailyLimitMinor
        val remainingDays = Finance.remainingBudgetDays(TimeUtils.todayDayOfMonth(), TimeUtils.daysInMonth())
        return Finance.suggestedDailyBudget(
            s.monthlyIncomeMinor, settings.fixedExpenses(s), s.savingsTargetMinor, remainingDays
        )
    }

    suspend fun spentToday(currency: String): Long {
        val now = System.currentTimeMillis()
        return txDao.expenseSum(TimeUtils.dayStart(now), TimeUtils.dayEnd(now))
    }

    suspend fun spentInRange(from: Long, to: Long): Long = txDao.expenseSum(from, to)
    suspend fun incomeInRange(from: Long, to: Long): Long = txDao.incomeSum(from, to)

    suspend fun categoryTotals(from: Long, to: Long): List<Pair<String, Long>> {
        val cats = catDao.allSync().associateBy { it.id }
        return txDao.expenseByCategory(from, to).map { (id, total) ->
            (cats[id]?.name ?: "Uncategorized") to total
        }
    }

    /**
     * Adds an expense from one quick-add line. Returns the saved row id, or null when
     * the line is invalid or a duplicate of a submission from the last 2 seconds.
     */
    suspend fun addQuickExpense(input: String, s: Settings): Long? {
        val parsed = ExpenseParser.parse(input, s.currency) ?: return null
        val now = System.currentTimeMillis()
        // Duplicate protection: identical amount + description within 2 seconds.
        val recent = txDao.recent(5).first()
        if (recent.any {
                it.type == TransactionType.EXPENSE &&
                    it.amountMinor == parsed.amountMinor &&
                    it.description == parsed.description &&
                    now - it.timestampMillis < 2_000
            }) return null
        val category = catDao.getByName(parsed.detectedCategory)
            ?: catDao.getByName("Uncategorized")
        val id = txDao.insert(
            TransactionEntity(
                amountMinor = parsed.amountMinor,
                currency = s.currency,
                description = parsed.description,
                categoryId = category?.id ?: 0,
                type = TransactionType.EXPENSE,
                timestampMillis = now
            )
        )
        onDataChanged()
        return id
    }

    suspend fun addTransaction(tx: TransactionEntity): Long {
        val id = txDao.insert(tx)
        onDataChanged()
        return id
    }

    suspend fun updateTransaction(tx: TransactionEntity) {
        txDao.update(tx)
        onDataChanged()
    }

    /** Deletes a transaction and returns it so the UI can offer Undo. */
    suspend fun deleteTransaction(id: Long): TransactionEntity? {
        val tx = txDao.getById(id) ?: return null
        txDao.delete(tx)
        onDataChanged()
        return tx
    }

    suspend fun restoreTransaction(tx: TransactionEntity) {
        txDao.insert(tx.copy(id = 0))
        onDataChanged()
    }

    /** Adds a manual income record. */
    suspend fun addIncome(amountMinor: Long, description: String, categoryName: String, s: Settings): Long {
        val category = catDao.getByName(categoryName) ?: catDao.getByName("Other")
        val id = txDao.insert(
            TransactionEntity(
                amountMinor = amountMinor, currency = s.currency, description = description,
                categoryId = category?.id ?: 0, type = TransactionType.INCOME,
                timestampMillis = System.currentTimeMillis()
            )
        )
        onDataChanged()
        return id
    }

    /**
     * Moves money to (positive) or from (negative, as a withdrawal) a savings goal.
     * Recorded as a TRANSFER — ordinary expense totals never change.
     */
    suspend fun transferToSavings(goalId: Long, amountMinor: Long, s: Settings, note: String = ""): Long {
        require(amountMinor != 0L) { "Transfer amount must not be zero" }
        val id = txDao.insert(
            TransactionEntity(
                amountMinor = amountMinor, currency = s.currency,
                description = if (amountMinor > 0) "Transfer to savings" else "Withdrawal from savings",
                categoryId = 0, type = TransactionType.TRANSFER, goalId = goalId,
                timestampMillis = System.currentTimeMillis(), note = note
            )
        )
        onDataChanged()
        return id
    }

    suspend fun goalBalance(goalId: Long): Long = txDao.goalBalance(goalId)

    suspend fun addSavingsGoal(name: String, targetMinor: Long, targetDateMillis: Long?): Long =
        goalDao.insert(
            SavingsGoalEntity(name = name, targetMinor = targetMinor, targetDateMillis = targetDateMillis, createdMillis = System.currentTimeMillis())
        )

    suspend fun addCategory(name: String, icon: String, colorHex: String): Long =
        catDao.insert(CategoryEntity(name = name, icon = icon, colorHex = colorHex))

    suspend fun updateCategory(category: CategoryEntity) = catDao.update(category)

    suspend fun addRecurringIncome(item: RecurringIncomeEntity): Long = incomeDao.insert(item)
    suspend fun updateRecurringIncome(item: RecurringIncomeEntity) = incomeDao.update(item)
    suspend fun deleteRecurringIncome(item: RecurringIncomeEntity) = incomeDao.delete(item)

    fun searchTransactions(query: String, categoryId: Long?, from: Long, to: Long) =
        txDao.search(query, categoryId, from, to)
}
