package com.spendmate.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CategorySum(val categoryId: Long, val totalMinor: Long)
data class DaySum(val dayStartMillis: Long, val totalMinor: Long)

@Dao
interface TransactionDao {
    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Delete
    suspend fun delete(tx: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC LIMIT :limit")
    fun recent(limit: Int = 50): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC")
    fun all(): Flow<List<TransactionEntity>>

    @Query(
        """SELECT * FROM transactions
           WHERE (:query = '' OR description LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%')
           AND (:categoryId IS NULL OR categoryId = :categoryId)
           AND timestampMillis BETWEEN :fromMillis AND :toMillis
           ORDER BY timestampMillis DESC"""
    )
    fun search(
        query: String,
        categoryId: Long?,
        fromMillis: Long,
        toMillis: Long
    ): Flow<List<TransactionEntity>>

    /** Sum of EXPENSE rows only — transfers to savings are NOT expenses. */
    @Query(
        """SELECT COALESCE(SUM(amountMinor),0) FROM transactions
           WHERE type = 'EXPENSE' AND timestampMillis BETWEEN :fromMillis AND :toMillis"""
    )
    suspend fun expenseSum(fromMillis: Long, toMillis: Long): Long

    @Query(
        """SELECT COALESCE(SUM(amountMinor),0) FROM transactions
           WHERE type = 'INCOME' AND timestampMillis BETWEEN :fromMillis AND :toMillis"""
    )
    suspend fun incomeSum(fromMillis: Long, toMillis: Long): Long

    @Query(
        """SELECT COALESCE(SUM(amountMinor),0) FROM transactions
           WHERE type = 'EXPENSE' AND timestampMillis BETWEEN :fromMillis AND :toMillis"""
    )
    fun expenseSumFlow(fromMillis: Long, toMillis: Long): Flow<Long>

    @Query(
        """SELECT categoryId, COALESCE(SUM(amountMinor),0) AS totalMinor FROM transactions
           WHERE type = 'EXPENSE' AND timestampMillis BETWEEN :fromMillis AND :toMillis
           GROUP BY categoryId ORDER BY totalMinor DESC"""
    )
    suspend fun expenseByCategory(fromMillis: Long, toMillis: Long): List<CategorySum>

    /** Saved amount for a goal = contributions minus withdrawals (TRANSFER rows). */
    @Query(
        """SELECT COALESCE(SUM(CASE WHEN amountMinor > 0 THEN amountMinor ELSE 0 END),0)
             - COALESCE(SUM(CASE WHEN amountMinor < 0 THEN -amountMinor ELSE 0 END),0)
           FROM transactions WHERE type = 'TRANSFER' AND goalId = :goalId"""
    )
    suspend fun goalBalance(goalId: Long): Long

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int
}

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    fun all(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    suspend fun allSync(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): CategoryEntity?
}

@Dao
interface SavingsGoalDao {
    @Insert
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(goal: SavingsGoalEntity): Long

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Delete
    suspend fun delete(goal: SavingsGoalEntity)

    @Query("SELECT * FROM savings_goals WHERE archived = 0 ORDER BY createdMillis ASC")
    fun active(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getById(id: Long): SavingsGoalEntity?
}

@Dao
interface RecurringIncomeDao {
    @Insert
    suspend fun insert(item: RecurringIncomeEntity): Long

    @Update
    suspend fun update(item: RecurringIncomeEntity)

    @Delete
    suspend fun delete(item: RecurringIncomeEntity)

    @Query("SELECT * FROM recurring_income ORDER BY name ASC")
    fun all(): Flow<List<RecurringIncomeEntity>>
}
