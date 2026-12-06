package com.spendmate.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Money is stored in minor units (e.g. fils for AED: AED 2.50 = 250) to avoid float errors. */
enum class TransactionType { EXPENSE, INCOME, TRANSFER }

@Entity(
    tableName = "transactions",
    indices = [Index("timestampMillis"), Index("categoryId"), Index("type")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val currency: String = "AED",
    val description: String = "",
    val categoryId: Long = 0,
    val type: TransactionType = TransactionType.EXPENSE,
    /** For TRANSFER rows: the savings goal this money moved to/from. Null otherwise. */
    val goalId: Long? = null,
    val timestampMillis: Long,
    val note: String = ""
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "label",
    val colorHex: String = "#5B8C5A",
    /** Optional monthly budget cap for this category, in minor units. Null = no cap. */
    val budgetMinor: Long? = null,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val targetDateMillis: Long? = null,
    val createdMillis: Long,
    val archived: Boolean = false
)

@Entity(
    tableName = "recurring_income",
    indices = [Index("enabled")]
)
data class RecurringIncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val frequency: String = "MONTHLY", // MONTHLY or WEEKLY
    val dayOfMonth: Int = 1,
    val enabled: Boolean = true,
    /** Last time the user confirmed applying this income. Never auto-applied. */
    val lastAppliedMillis: Long? = null
)

/** The 14 default categories from the product spec. */
fun defaultCategories(): List<CategoryEntity> = listOf(
    "Food & Drinks" to "restaurant",
    "Groceries" to "shopping_cart",
    "Transport" to "directions_bus",
    "Petrol" to "local_gas_station",
    "Shopping" to "shopping_bag",
    "Bills" to "receipt",
    "Rent" to "home",
    "Entertainment" to "movie",
    "Health" to "favorite",
    "Education" to "school",
    "Personal Care" to "spa",
    "Family" to "family_restroom",
    "Other" to "more_horiz",
    "Uncategorized" to "label"
).mapIndexed { i, (name, icon) ->
    CategoryEntity(name = name, icon = icon, isDefault = true, sortOrder = i)
}
