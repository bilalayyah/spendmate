package com.spendmate.app.domain

/** Result of parsing one quick-add line such as "2", "2 tea" or "15 taxi". */
data class ParsedExpense(
    val amountMinor: Long,
    val description: String,
    val detectedCategory: String
)

object ExpenseParser {
    private val amountFirst = Regex("""^(\d+(?:\.\d{1,2})?)\s*(.*)$""")

    /**
     * Local keyword matching. Runs fully on-device; if nothing matches the
     * expense is still saved — it just falls back to "Uncategorized".
     */
    private val keywords: List<Pair<List<String>, String>> = listOf(
        listOf("tea", "coffee", "chai", "karak", "juice", "restaurant", "lunch", "dinner", "breakfast", "burger", "pizza", "cafe", "food", "snack", "shawarma") to "Food & Drinks",
        listOf("groceries", "grocery", "supermarket", "carrefour", "lulu", "spinneys", "market") to "Groceries",
        listOf("taxi", "bus", "metro", "uber", "careem", "transport", "train", "parking", "toll", "salik") to "Transport",
        listOf("petrol", "fuel", "gas", "diesel", "adnoc", "enoc") to "Petrol",
        listOf("shopping", "clothes", "shoes", "mall", "amazon", "noon", "gift") to "Shopping",
        listOf("electricity", "dewa", "water", "internet", "mobile", "phone bill", "du", "etisalat", "bill") to "Bills",
        listOf("rent", "landlord") to "Rent",
        listOf("movie", "cinema", "netflix", "game", "concert", "entertainment") to "Entertainment",
        listOf("doctor", "pharmacy", "medicine", "hospital", "clinic", "gym", "health") to "Health",
        listOf("school", "course", "book", "tuition", "education", "university") to "Education",
        listOf("salon", "barber", "haircut", "spa", "personal care") to "Personal Care",
        listOf("family", "kids", "children", "school fees") to "Family"
    )

    fun detectCategory(description: String): String {
        val lower = description.lowercase().trim()
        if (lower.isEmpty()) return "Uncategorized"
        for ((words, category) in keywords) {
            if (words.any { lower.contains(it) }) return category
        }
        return "Uncategorized"
    }

    /**
     * Parses "2" -> (200, "", Uncategorized), "2 tea" -> (200, "tea", Food & Drinks).
     * Returns null when the line does not start with a positive number.
     */
    fun parse(input: String, currency: String = "AED"): ParsedExpense? {
        val match = amountFirst.find(input.trim()) ?: return null
        val amountMinor = Finance.parseAmountToMinor(match.groupValues[1], currency)
            ?: return null
        val description = match.groupValues[2].trim()
        return ParsedExpense(
            amountMinor = amountMinor,
            description = description,
            detectedCategory = detectCategory(description)
        )
    }
}
